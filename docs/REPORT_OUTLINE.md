# Báo cáo Chuyên đề: Thiết kế kiến trúc ứng dụng Android Offline-First và xử lý bất đồng bộ nâng cao

## 1. Giới thiệu bài toán & Kiến trúc tổng thể
Các ứng dụng di động thực tế thường xuyên hoạt động trong môi trường mạng không ổn định (thang máy, tầng hầm, di chuyển ngoài trời). Nếu xây dựng theo mô hình Online-First truyền thống, mọi thao tác đọc/ghi đều phụ thuộc trực tiếp vào REST API, gây ra màn hình chờ kéo dài, lỗi mạng liên tục và mất dữ liệu người dùng nhập khi rớt kết nối.

Mô hình **Offline-First** giải quyết triệt để vấn đề này bằng 2 nguyên lý nền tảng:
1. **Single Source of Truth (SSOT):** Room Database là nguồn dữ liệu duy nhất phát ra cho UI thông qua Kotlin `Flow`. Network chỉ đóng vai trò đồng bộ dữ liệu với Local DB.
2. **Eventual Consistency & Outbox Pattern:** Mọi thao tác tạo/sửa/xóa của người dùng đều được ghi ngay vào Room (Optimistic UI) kèm theo một bản ghi tác vụ trong hàng đợi `outbox_operations` trong cùng một `@Transaction`. Dữ liệu sẽ được đồng bộ dần lên server khi có kết nối mạng.

```mermaid
flowchart LR
    UI["Compose UI"] --> VM["TaskListViewModel (UDF + SavedStateHandle)"]
    VM --> REPO["OfflineFirstTaskRepository"]
    REPO --> ROOM[("Room DB: tasks + outbox_operations")]
    REPO --> WM["WorkManager (SyncWorker)"]
    WM --> ENGINE["SyncEngine (Mutex: Push Outbox -> Pull Merge)"]
    ENGINE <--> API["REST API (Mock Server / Optimistic Lock)"]
```

---

## 2. Phân tích thiết kế từng tầng

### 2.1. UI Layer & Quản lý trạng thái (UDF + Process Death)
* **Immutable `TaskListUiState`:** Tập trung danh sách task, từ khóa tìm kiếm, bộ lọc, trạng thái mạng và tóm tắt đồng bộ (`pendingCount`, `conflictCount`, `isSyncing`).
* **One-off Events (`Channel`):** Các thông báo Snackbar được phát qua `Channel<TaskUiEvent>` và tiêu thụ bằng `receiveAsFlow()`, tránh lỗi hiện lại thông báo khi xoay màn hình.
* **Sống sót qua Process Death:** Các trạng thái điều hướng nhẹ (`search_query`, `selected_filter`) lưu trong `SavedStateHandle`, còn toàn bộ dữ liệu nghiệp vụ được bền vững hóa trong Room và WorkManager SQLite.

### 2.2. Data Layer, Outbox Pattern & Conflict Resolution
* **Metadata đồng bộ trong `TaskEntity`:**
  * `id`: UUID sinh tại client để đảm bảo `POST /api/tasks` có tính **Idempotent** (gửi lại khi retry không sinh bản ghi trùng).
  * `version`: Số phiên bản phục vụ **Optimistic Locking**.
  * `isDeleted`: Cờ xóa mềm (Tombstone) giúp đồng bộ thao tác xóa trước khi xóa cứng khỏi DB cục bộ.
  * `syncStatus`: Phân biệt rõ `SYNCED`, `PENDING_CREATE`, `PENDING_UPDATE`, `PENDING_DELETE`, `CONFLICT`.
* **Coalescing trong `TaskDao.saveLocalMutationAndEnqueue`:**
  * Sửa một task đang `PENDING_CREATE`: giữ nguyên lệnh `CREATE` trong Outbox (khi sync sẽ đọc trạng thái mới nhất từ `tasks`).
  * Xóa một task đang `PENDING_CREATE`: xóa ngay bản ghi khỏi cả `tasks` và `outbox_operations` mà không cần gọi API.
* **Giải quyết xung đột (HTTP 409 Conflict):**
  * Khi client gửi `PUT /api/tasks/{id}` kèm `baseVersion` cũ hơn `version` trên server, server trả về `409 Conflict` kèm `serverTask`.
  * `SyncEngine` lưu bản snapshot của server vào `TaskEntity`, chuyển `syncStatus = CONFLICT`, đồng thời xóa bỏ outbox operation đang kẹt để tránh vòng lặp retry vô tận.
  * Người dùng chọn một trong 3 phương án: `KEEP_LOCAL` (ép ghi đè kèm `serverVersion`), `KEEP_SERVER` (chấp nhận bản server), hoặc `MERGE_BOTH`.
* **Safe Pull Merge:** Khi tải danh sách từ server về, `SyncEngine` chỉ ghi đè các bản ghi cục bộ đang ở trạng thái `SYNCED`, bảo vệ toàn vẹn các thay đổi `PENDING_*` hoặc `CONFLICT` chưa được đồng bộ.

### 2.3. Xử lý bất đồng bộ nâng cao (Coroutines & Flow)
* **Phân cấp Scope:** Tác vụ quan sát UI chạy trong `viewModelScope`; tác vụ ghi/đồng bộ dùng `@ApplicationScope` (`SupervisorJob`) để không bị hủy ngang khi người dùng rời màn hình.
* **Bảo toàn `CancellationException`:** Mọi khối `try/catch` trong `RetryPolicy`, `SyncEngine`, `SyncWorker` đều bắt riêng và ném lại `CancellationException` để tuân thủ hủy hợp tác.
* **Kiểm soát tranh chấp với `Mutex`:** `SyncEngine.sync()` khóa bằng `syncMutex.withLock` nhằm tuần tự hóa các yêu cầu sync đồng thời từ UI, `NetworkMonitor` và `WorkManager`.
* **Flow Pipeline trong `TaskListViewModel`:**
  * `searchQuery.debounce(300).distinctUntilChanged().flatMapLatest { ... }` tránh query thừa và hủy truy vấn cũ.
  * `combine(...)` hợp nhất 6 luồng dữ liệu thành `StateFlow<TaskListUiState>` dùng `SharingStarted.WhileSubscribed(5_000)`.
  * `ConnectivityManagerNetworkMonitor` bọc `NetworkCallback` bằng `callbackFlow` + `awaitClose`.

### 2.4. Đồng bộ nền bền bỉ (WorkManager) & Kiểm thử
* **`SyncWorker` (`@HiltWorker`):** Tích hợp `HiltWorkerFactory` (đã vô hiệu hóa `WorkManagerInitializer` mặc định trong `AndroidManifest.xml`). Trả về `Result.success()`, `Result.retry()` cho lỗi mạng/5xx (với `BackoffPolicy.EXPONENTIAL`), hoặc `Result.failure()` khi vượt quá `MAX_RETRY_ATTEMPTS = 5`.
* **`WorkManagerSyncScheduler`:** Sử dụng `ExistingWorkPolicy.APPEND_OR_REPLACE` cho sync tức thì và `ExistingPeriodicWorkPolicy.KEEP` (chu kỳ 15 phút) với ràng buộc `NetworkType.CONNECTED`.
* **Chiến lược kiểm thử:**
  * `SyncEngineTest` & `OfflineFirstTaskRepositoryTest`: Dùng Robolectric + Room In-Memory DB + `FakeTaskApiService`.
  * `TaskListViewModelTest`: Dùng `runTest`, `StandardTestDispatcher` (`advanceTimeBy(301)`) và `Turbine`.
  * `SyncWorkerTest`: Dùng `TestListenableWorkerBuilder` với custom `WorkerFactory`.

---

## 3. Bộ câu hỏi Q&A Phản biện mở rộng

1. **Tại sao không dùng `GlobalScope` cho đồng bộ nền?**
   `GlobalScope` không có cấu trúc cha-con, không thể tiêm `TestDispatcher` để kiểm thử và dễ rò rỉ tài nguyên. Dùng `@ApplicationScope` kết hợp DI vừa kiểm soát được vòng đời, vừa thay thế được bằng `TestScope` khi viết unit test.
2. **Tại sao dùng `Mutex` thay cho `synchronized`?**
   `synchronized` khóa cứng OS thread và không thể gọi hàm `suspend` (như Retrofit/Room) bên trong. `Mutex` của `kotlinx.coroutines` chỉ tạm dừng (suspend) coroutine chờ khóa mà không làm tắc thread.
3. **Sự khác nhau giữa `StateFlow` và `SharedFlow` / `Channel`?**
   `StateFlow` luôn có 1 giá trị hiện tại, tự bỏ qua giá trị trùng (`equals`) — phù hợp cho UI State. `Channel` / `SharedFlow(replay = 0)` phù hợp cho sự kiện xảy ra một lần (Snackbar, Navigation) để không bị lặp khi xoay màn hình.
4. **Điều gì xảy ra nếu user tắt app ngay khi vừa nhấn lưu offline?**
   Thao tác ghi vào Room + Outbox đã commit nguyên tử trong `@Transaction` và lệnh `WorkManager` đã được lưu vào SQLite của hệ thống. Khi thiết bị có mạng trở lại, `SyncWorker` sẽ tự chạy và đồng bộ ngay cả khi app chưa được mở lại.

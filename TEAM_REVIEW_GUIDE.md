# Hướng dẫn Review & Chỉnh sửa cho Nhóm 4 Thành viên

Tài liệu này giúp 3 thành viên còn lại review nhanh mã nguồn, unit tests và phần slide của mình mà không gây xung đột Git.

---

## Quy tắc làm việc trên Git (Tránh Merge Conflict)

1. Mỗi thành viên chỉ chỉnh sửa file Slide được phân công trong `slides/pages/`.
2. Không sửa chung `slides/slides.md` trừ khi cần thêm cấu hình toàn cục; nội dung từng phần nằm tách biệt theo từng file.
3. Khi sửa code trong `android-app/`, **giữ nguyên các thẻ `// #region ...` và `// #endregion ...`** vì `slides/scripts/sync-snippets.mjs` (tự động chạy trước `npm run dev` / `npm run build`) sẽ đồng bộ các đoạn code này vào `slides/snippets/` để Slidev hiển thị trực tiếp!

---

## Phân công sở hữu file & Checklist Review

### Thành viên 1 — Team Lead, Kiến trúc & UI (`01-architecture.md`)
* **Files phụ trách:**
  * Slide: `slides/pages/01-architecture.md` & `slides/slides.md`
  * Code: `ui/TaskListUiState.kt`, `ui/TaskListScreen.kt`, `ui/components/*`, `ui/theme/Theme.kt`, `MainActivity.kt`, `OfflineFirstApp.kt`
* **Checklist review:**
  * [ ] Điền đầy đủ Họ tên / MSSV của 4 thành viên vào slide bìa (`slides/slides.md`).
  * [ ] Kiểm tra sơ đồ Mermaid kiến trúc MAD và luồng SSOT đã đúng ý nhóm chưa.
  * [ ] Tập trình bày phần giải thích UDF (`TaskListUiState` vs `Channel<TaskUiEvent>`) và Process Death (`SavedStateHandle`).

### Thành viên 2 — Dữ liệu, Outbox & Conflict (`02-data-sync.md`)
* **Files phụ trách:**
  * Slide: `slides/pages/02-data-sync.md`
  * Code: `data/local/entity/*`, `data/local/dao/*`, `data/local/AppDatabase.kt`, `data/remote/*`, `data/repository/OfflineFirstTaskRepository.kt`, `mock-server/server.js`
  * Test: `data/repository/OfflineFirstTaskRepositoryTest.kt`
* **Checklist review:**
  * [ ] Kiểm tra schema bảng `tasks` & `outbox_operations` cùng quy tắc coalescing trong `TaskDao.saveLocalMutationAndEnqueue`.
  * [ ] Review logic `resolveConflict` (3 phương án `KEEP_LOCAL`, `KEEP_SERVER`, `MERGE_BOTH`).
  * [ ] Chạy thử `npm test` trong `mock-server/` và nắm rõ Sequence Diagram Push &rarr; Pull.

### Thành viên 3 — Bất đồng bộ Coroutines & Flow (`03-coroutines-flow.md`)
* **Files phụ trách:**
  * Slide: `slides/pages/03-coroutines-flow.md`
  * Code: `core/dispatchers/AppDispatchers.kt`, `core/network/NetworkMonitor.kt`, `core/util/RetryPolicy.kt`, `data/sync/SyncEngine.kt` (`Mutex`), `ui/TaskListViewModel.kt`
* **Checklist review:**
  * [ ] Review `SyncEngine.sync()` sử dụng `Mutex.withLock` và xử lý `CancellationException`.
  * [ ] Kiểm tra pipeline `debounce(300)` + `distinctUntilChanged` + `flatMapLatest` + `combine` + `WhileSubscribed(5_000)` trong `TaskListViewModel`.
  * [ ] Giải thích được lý do dùng `callbackFlow` + `awaitClose` trong `ConnectivityManagerNetworkMonitor`.

### Thành viên 4 — WorkManager, Edge Cases & Kiểm thử (`04-workmanager-testing.md`)
* **Files phụ trách:**
  * Slide: `slides/pages/04-workmanager-testing.md` & `slides/pages/05-demo-qa.md`
  * Code: `data/sync/SyncWorker.kt`, `data/sync/SyncScheduler.kt`, `AndroidManifest.xml` (WorkManagerInitializer)
  * Test: `data/sync/SyncEngineTest.kt`, `ui/TaskListViewModelTest.kt`, `worker/SyncWorkerTest.kt`
* **Checklist review:**
  * [ ] Kiểm tra cấu hình `HiltWorkerFactory` + `WorkManagerInitializer` (`tools:node="remove"`) trong `AndroidManifest.xml`.
  * [ ] Chạy `./gradlew.bat :app:testDebugUnitTest` và chụp màn hình kết quả pass nếu muốn bổ sung vào báo cáo.
  * [ ] Chuẩn bị kịch bản demo #3 (Kill app + WorkManager tự sync) và #5 (Fault Injection HTTP 500).

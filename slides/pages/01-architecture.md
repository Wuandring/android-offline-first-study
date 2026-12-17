---
layout: section
---

# Phần 1: Kiến trúc Offline-First & Single Source of Truth
**Phụ trách: Thành viên 1 (Team Lead & Architecture)**

<!--
TV 1 bắt đầu Phần 1: Đặt vấn đề tại sao app di động hiện đại không thể giả định lúc nào cũng có mạng 4G/Wi-Fi ổn định, và cách thiết kế kiến trúc MAD chuẩn Google để giải quyết bài toán này.
-->

---

# Tư duy Offline-First vs. Online-First & Cache-First

| Tiêu chí | Online-First | Cache-First (HTTP Cache) | Offline-First (SSOT + Outbox) |
| :--- | :--- | :--- | :--- |
| **Nguồn dữ liệu cho UI** | Trả trực tiếp từ API | API ưu tiên, fallback cache | **100% từ Local DB (Room)** |
| **Đọc khi mất mạng** | Lỗi màn hình trắng | Chỉ xem được URL cũ | **Đọc, tìm kiếm, lọc bình thường** |
| **Ghi khi mất mạng** | Chặn thao tác / báo lỗi | Không hỗ trợ ghi | **Optimistic UI + xếp hàng Outbox** |
| **Mô hình nhất quán** | Strong Consistency | Weak / Stale Cache | **Eventual Consistency** |
| **Độ phức tạp** | Thấp | Trung bình | Cao (cần xử lý xung đột & sync) |

<div class="bp-callout mt-4">
  <strong>Đánh đổi cốt lõi (Trade-off):</strong> Offline-First chấp nhận <em>Eventual Consistency</em> (nhất quán sau cùng) để đổi lấy trải nghiệm tức thì (zero-latency UI) và khả năng làm việc liên tục không phụ thuộc kết nối.
</div>

<!--
Nhấn mạnh sự khác biệt giữa "cache HTTP cho có" và "Offline-First thực thụ": Offline-First không chỉ đọc offline mà còn cho phép TẠO, SỬA, XÓA offline an toàn rồi đồng bộ sau.
-->

---

# Kiến trúc Modern Android Development (MAD) phân tầng

```mermaid
flowchart LR
    UI["UI Layer<br/>(Compose + CollectWithLifecycle)"] -->|"User Actions"| VM["TaskListViewModel<br/>(UDF + SavedStateHandle)"]
    VM -->|"Observe Flow"| UC["Domain UseCases<br/>(ObserveTasks / ResolveConflict)"]
    UC -->|"Interface"| REPO["OfflineFirstTaskRepository<br/>(SSOT Coordinator)"]
    REPO -->|"Reactive Flow / @Transaction"| ROOM[("Room DB<br/>tasks + outbox_operations")]
    REPO -->|"Enqueue"| WM["WorkManager<br/>(SyncWorker)"]
    WM -->|"Mutex Lock"| ENGINE["SyncEngine<br/>(Push Outbox -> Pull Merge)"]
    ENGINE <-->|"Retrofit + OkHttp"| API["REST API<br/>(Mock Server / Optimistic Lock)"]
    ENGINE <-->|"Update & Merge"| ROOM
```

<div class="mt-3 text-sm text-slate-600">
  Nguyên tắc phụ thuộc: <strong>UI Layer &rarr; Domain Layer &larr; Data Layer</strong>. Domain không phụ thuộc Android SDK hay Room/Retrofit, giúp dễ test và bảo trì.
</div>

<!--
Chỉ rõ mũi tên trên sơ đồ: UI chỉ quan sát dữ liệu từ Room thông qua Repository, không bao giờ nhận trực tiếp DTO từ Retrofit trả về để hiển thị lên màn hình.
-->

---

# Single Source of Truth (SSOT) hoạt động thế nào?

<div class="grid grid-cols-2 gap-4 mt-2">
<div class="bp-panel">
  <h2>Sai lầm phổ biến (Dual Source)</h2>
  <ul class="mt-2 space-y-1.5">
    <li>UI hiển thị danh sách từ API response.</li>
    <li>Đồng thời đọc/ghi một bản copy khác trong DB.</li>
    <li>Dễ lệch dữ liệu giữa màn hình danh sách và màn hình chi tiết.</li>
    <li>Khi vừa sửa offline vừa pull API, UI bị giật hoặc mất dữ liệu.</li>
  </ul>
</div>
<div class="bp-panel" style="border-color: var(--bp-teal);">
  <h2>Chuẩn SSOT với Room</h2>
  <ul class="mt-2 space-y-1.5">
    <li><span class="bp-badge bp-badge-teal">1 nguồn duy nhất</span> UI chỉ subscribe <code>Flow&lt;List&lt;Task&gt;&gt;</code> từ Room.</li>
    <li>Dữ liệu từ Network <strong>chỉ ghi vào Room</strong>, không trả thẳng lên UI.</li>
    <li>Mọi thay đổi cục bộ hoặc từ Server đều tự động đẩy qua Room reactive stream.</li>
    <li>Đảm bảo đồng nhất dữ liệu trên toàn bộ ứng dụng.</li>
  </ul>
</div>
</div>

<div class="bp-callout mt-4">
  <strong>Quy tắc vàng SSOT:</strong> Network là nguồn đồng bộ (<em>source of sync</em>), không phải nguồn hiển thị (<em>source of truth</em>).
</div>

<!--
Giải thích rõ câu chốt: Network chỉ là kênh đồng bộ với backend; Room mới là Single Source of Truth cho toàn bộ giao diện.
-->

---

# Unidirectional Data Flow (UDF) & Modeling UI State

<div class="grid grid-cols-12 gap-4 items-start">
<div class="col-span-5 space-y-2">
  <div class="bp-panel">
    <h2>1. Immutable UiState</h2>
    <p>Gộp toàn bộ trạng thái màn hình (<code>tasks</code>, <code>isOnline</code>, <code>syncSummary</code>, <code>filter</code>) vào 1 <code>data class</code> bất biến duy nhất.</p>
  </div>
  <div class="bp-panel">
    <h2>2. Tách One-off Events</h2>
    <p>Snackbar / Navigation phát qua <code>Channel</code> + <code>receiveAsFlow()</code>, không nhét vào UiState để tránh lặp khi xoay màn hình.</p>
  </div>
  <div class="bp-panel">
    <h2>3. Ngữ nghĩa trạng thái rõ ràng</h2>
    <p>Phân biệt <code>Offline</code>, <code>Pending</code>, <code>Syncing</code> và <code>Conflict</code> trực quan trên UI.</p>
  </div>
</div>
<div class="col-span-7">

<<< @/snippets/TaskListUiState.kt#ui-state-udf

</div>
</div>

<!--
Code bên phải là code thật từ file TaskListUiState.kt trong demo app. Nhấn mạnh lý do tách TaskUiEvent ra khỏi TaskListUiState: tránh bug hiển thị lại Snackbar sau configuration change.
-->

---

# Process Death & Bảo toàn trạng thái với `SavedStateHandle`

<div class="grid grid-cols-2 gap-4 mt-2">
<div class="bp-panel">
  <h2>Process Death là gì?</h2>
  <ul class="mt-2 space-y-2">
    <li>Khi app xuống nền và OS thiếu RAM, Android <strong>kill tiến trình app</strong>.</li>
    <li><code>ViewModel</code> thông thường <strong>bị hủy sạch</strong>, mất hết biến trong RAM.</li>
    <li>Khi người dùng quay lại app, Android tạo lại Activity và khôi phục <code>SavedStateHandle</code> từ Bundle.</li>
  </ul>
</div>
<div class="bp-panel">
  <h2>Cách demo app xử lý</h2>
  <ul class="mt-2 space-y-2">
    <li>Dữ liệu nghiệp vụ (Tasks, Outbox) đã an toàn trong <strong>Room DB</strong>.</li>
    <li>Trạng thái UI nhẹ (<code>searchQuery</code>, <code>selectedFilter</code>) lưu bằng <code>savedStateHandle.getStateFlow(...)</code>.</li>
    <li>Quay lại app sau khi bị OS kill vẫn giữ nguyên từ khóa tìm kiếm và bộ lọc đang chọn.</li>
  </ul>
</div>
</div>

```kotlin
// Trích từ TaskListViewModel.kt — tự động sống sót qua Process Death
private val searchQuery = savedStateHandle.getStateFlow(KEY_QUERY, "")
private val selectedFilter = savedStateHandle.getStateFlow(KEY_FILTER, TaskFilter.ALL)
```

<!--
Phân biệt cho giảng viên: Xoay màn hình thì ViewModel sống sót; Process Death thì ViewModel chết, chỉ SavedStateHandle và Room/WorkManager là còn tồn tại.
-->

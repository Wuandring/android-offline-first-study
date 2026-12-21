---
layout: section
---

# Phần 1: Kiến trúc & SSOT
**Tống Phúc Thiện (24120141)**

<!--
Thiện chuyển vào Phần 1: vì sao app di động không thể giả định lúc nào cũng có mạng ổn định, và kiến trúc Offline-First của Google giải quyết thế nào.
-->

---

# Offline-First vs. Online-First & Cache-First

| Tiêu chí | Online-First | Cache-First | Offline-First |
| :--- | :--- | :--- | :--- |
| **Nguồn UI** | API | API → Cache | **100% Room DB** |
| **Đọc offline** | Lỗi | Xem bản cũ | **Đầy đủ** |
| **Ghi offline** | Chặn | Không hỗ trợ | **Optimistic + Outbox** |
| **Nhất quán** | Strong | Stale cache | **Eventual** |

<div class="bp-callout mt-6">
  Đánh đổi <strong>Eventual Consistency</strong> lấy <strong>UI tức thì</strong> &amp; <strong>không mất dữ liệu</strong>.
</div>

<!--
Lời nói mẫu (~50s):
Thực tế app hay mất mạng (thang máy, tầng hầm). Online-First mất mạng là quay tròn/lỗi. Cache-First khá hơn vì đọc lại được bản cũ nhưng không tạo/sửa được.
Offline-First đọc 100% từ Room DB, cho phép tạo/sửa/xóa offline rồi xếp hàng đồng bộ sau.
Đánh đổi: dữ liệu máy và server lệch nhau tạm thời (Eventual Consistency) để đổi lấy trải nghiệm tức thì.
-->

---

# Kiến trúc MAD phân tầng

```mermaid
flowchart LR
    UI["Compose UI<br/>collectAsStateWithLifecycle"] --> VM["ViewModel<br/>UDF + SavedStateHandle"]
    VM --> UC["Domain<br/>UseCases"]
    UC --> REPO["Repository<br/>SSOT"]
    REPO --> ROOM[("Room DB<br/>tasks + outbox")]
    REPO --> WM["WorkManager"]
    WM --> ENGINE["SyncEngine<br/>Mutex"]
    ENGINE <--> API["REST API"]
    ENGINE <--> ROOM
```

<div class="mt-5 text-center text-base font-semibold text-slate-700">
  UI Layer &nbsp;&rarr;&nbsp; Domain Layer (thuần Kotlin) &nbsp;&larr;&nbsp; Data Layer
</div>

<!--
Lời nói mẫu (~45s):
Chỉ từ trái sang phải trên sơ đồ:
- UI Compose quan sát ViewModel bằng collectAsStateWithLifecycle().
- Domain thuần Kotlin, không dính Android SDK/Room/Retrofit nên dễ test.
- OfflineFirstTaskRepository điều phối Room (tasks + outbox_operations), WorkManager và SyncEngine nói chuyện với API.
-->

---

# Single Source of Truth (SSOT)

<div class="grid grid-cols-2 gap-6 mt-4">
<div class="bp-panel">
  <h2>Dual Source (dễ lỗi)</h2>
  <ul class="mt-2 space-y-2">
    <li>UI hiển thị thẳng từ API</li>
    <li>Song song lưu bản khác ở DB</li>
    <li>Lệch dữ liệu khi sửa offline</li>
  </ul>
</div>
<div class="bp-panel" style="border-color: var(--bp-teal);">
  <h2>SSOT (Room)</h2>
  <ul class="mt-2 space-y-2">
    <li>UI chỉ nghe <code>Flow</code> từ Room</li>
    <li>API ghi vào Room, không đẩy lên UI</li>
    <li>Đồng nhất toàn ứng dụng</li>
  </ul>
</div>
</div>

<div class="bp-callout mt-6 text-center text-base">
  <strong>Network</strong> là nguồn đồng bộ &nbsp;&bull;&nbsp; <strong>Room</strong> là nguồn hiển thị
</div>

<!--
Lời nói mẫu (~45s):
Sai lầm phổ biến là để UI vừa lấy API vừa lưu DB → sửa offline rồi pull API về rất dễ lệch/giật UI.
Với SSOT, UI chỉ subscribe một Flow duy nhất từ Room. Network chỉ ghi vào Room, Room tự phát ra danh sách mới cho UI.
Câu chốt: Network là nguồn đồng bộ, Room mới là nguồn hiển thị.
-->

---

# UDF & Modeling UI State

<div class="grid grid-cols-12 gap-5 items-start mt-2">
<div class="col-span-5 space-y-3">
  <div class="bp-panel">
    <h2>1. Immutable UiState</h2>
    <p>1 <code>data class</code> duy nhất cho cả màn hình.</p>
  </div>
  <div class="bp-panel">
    <h2>2. One-off Events (<code>Channel</code>)</h2>
    <p>Tách Snackbar tránh lặp khi xoay máy.</p>
  </div>
  <div class="bp-panel">
    <h2>3. Ngữ nghĩa rõ</h2>
    <p><code>Offline</code> &bull; <code>Pending</code> &bull; <code>Conflict</code></p>
  </div>
</div>
<div class="col-span-7">

<<< @/snippets/TaskListUiState.kt#ui-state-udf

</div>
</div>

<!--
Lời nói mẫu (~50s):
Code bên phải lấy trực tiếp từ TaskListUiState.kt.
Mọi trạng thái màn hình gom vào 1 data class bất biến TaskListUiState.
Riêng sự kiện hiện 1 lần (Snackbar) tách qua Channel + receiveAsFlow(): nếu nhét vào UiState thì xoay màn hình sẽ bị hiện lại Snackbar cũ.
-->

---

# Process Death & `SavedStateHandle`

<div class="grid grid-cols-2 gap-5 mt-3">
<div class="bp-panel">
  <h2>Xoay màn hình</h2>
  <p class="mt-1"><code>ViewModel</code> <strong>còn sống</strong> → giữ nguyên RAM.</p>
</div>
<div class="bp-panel" style="border-color: var(--bp-conflict);">
  <h2>Process Death (thiếu RAM)</h2>
  <p class="mt-1"><code>ViewModel</code> <strong>bị hủy sạch</strong>.</p>
</div>
</div>

<div class="mt-4">

<<< @/snippets/TaskListViewModel.kt#saved-state-handle

</div>

<div class="bp-callout mt-4">
  <strong>Room DB</strong> giữ dữ liệu lớn &nbsp;&bull;&nbsp; <strong>SavedStateHandle</strong> giữ query / filter nhẹ.
</div>

<!--
Lời nói mẫu (~50s) + chuyển phần:
Phân biệt xoay màn hình (ViewModel sống) với Process Death (OS kill app khi thiếu RAM, ViewModel bay sạch).
Cách demo xử lý: dữ liệu nghiệp vụ nằm bền vững trong Room; trạng thái nhẹ như searchQuery, selectedFilter lưu qua savedStateHandle.getStateFlow(...).
Chuyển phần: "Đó là kiến trúc và tầng UI. Bên dưới Room lưu gì và xử lý xung đột thế nào? Em xin nhường lại cho bạn Thức trình bày Phần 2."
-->

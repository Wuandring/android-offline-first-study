---
layout: section
---

<div class="chapter">01</div>

# Phần 1: Kiến trúc & SSOT

<div class="question">Bạn đang ở tầng hầm, muốn xem và sửa danh sách việc cần làm</div><div class="byline">Tống Phúc Thiện · 24120141</div>

<!--
Thiện chuyển vào Phần 1: vì sao app di động không thể giả định lúc nào cũng có mạng ổn định, và kiến trúc Offline-First của Google giải quyết thế nào.
-->

---

<div class="folio"><b>Android Offline-First</b><span>Kiến trúc ứng dụng</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Offline-First vs Online-First & Cache-First

| Tiêu chí | Online-First | Cache-First | Offline-First |
| :--- | :--- | :--- | :--- |
| **Nguồn UI** | API | API → Cache | **100% Room DB** |
| **Đọc offline** | Lỗi | Xem bản cũ | **Đầy đủ** |
| **Ghi offline** | Chặn | Không hỗ trợ | **Optimistic + Outbox** |
| **Nhất quán** | Strong | Stale cache | **Eventual** |

<div class="insight">Đánh đổi <strong>Eventual Consistency</strong> lấy <strong>UI tức thì</strong> &amp; <strong>không mất dữ liệu</strong></div>

<!--
Lời nói mẫu (~50s):
Thực tế app hay mất mạng (thang máy, tầng hầm). Online-First mất mạng là quay tròn/lỗi. Cache-First khá hơn vì đọc lại được bản cũ nhưng không tạo/sửa được.
Offline-First đọc 100% từ Room DB, cho phép tạo/sửa/xóa offline rồi xếp hàng đồng bộ sau.
Đánh đổi: dữ liệu máy và server lệch nhau tạm thời (Eventual Consistency) để đổi lấy trải nghiệm tức thì.
-->

---

<div class="folio"><b>Android Offline-First</b><span>Kiến trúc ứng dụng</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Kiến trúc MAD phân tầng

<img src="./mad-architecture.svg" alt="Compose UI → ViewModel → Domain → Repository. Repository ghi vào Room và lên lịch qua WorkManager. SyncEngine đồng bộ hai chiều với Room và REST API." style="width:100%;height:auto">

<div class="insight">UI Layer → <strong>Domain Layer</strong> (thuần Kotlin) ← Data Layer</div>

<!--
Lời nói mẫu (~45s):
Chỉ từ trái sang phải trên sơ đồ:
- UI Compose quan sát ViewModel bằng collectAsStateWithLifecycle().
- Domain thuần Kotlin, không dính Android SDK/Room/Retrofit nên dễ test.
- OfflineFirstTaskRepository điều phối Room (tasks + outbox_operations), WorkManager và SyncEngine nói chuyện với API.
-->

---

<div class="folio"><b>Android Offline-First</b><span>Kiến trúc ứng dụng</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Single Source of Truth (SSOT)

<div class="columns">
  <div class="unit"><div class="eyebrow">01</div><h2>Dual Source (dễ lỗi)</h2><ul><li>UI hiển thị thẳng từ API</li><li>Song song lưu bản khác ở DB</li><li>Lệch dữ liệu khi sửa offline</li></ul></div>
  <div class="unit"><div class="eyebrow">02</div><h2>SSOT (Room)</h2><ul><li>UI chỉ nghe Flow từ Room</li><li>API ghi vào Room, không đẩy lên UI</li><li>Đồng nhất toàn ứng dụng</li></ul></div>
</div>

<div class="insight"><strong>Network</strong> là nguồn đồng bộ • <strong>Room</strong> là nguồn hiển thị</div>

<!--
Lời nói mẫu (~45s):
Sai lầm phổ biến là để UI vừa lấy API vừa lưu DB → sửa offline rồi pull API về rất dễ lệch/giật UI.
Với SSOT, UI chỉ subscribe một Flow duy nhất từ Room. Network chỉ ghi vào Room, Room tự phát ra danh sách mới cho UI.
Câu chốt: Network là nguồn đồng bộ, Room mới là nguồn hiển thị.
-->

---

<div class="folio"><b>Android Offline-First</b><span>Kiến trúc ứng dụng</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# UDF & Modeling UI State

<div class="sample" style="grid-template-columns: 31% 1fr">
<div class="explain">
  <h2>1 — Immutable UiState</h2><p>1 data class duy nhất cho cả màn hình</p>
  <h2>2 — One-off Events (Channel)</h2><p>Tách Snackbar tránh lặp khi xoay máy</p>
  <h2>3 — Ngữ nghĩa rõ</h2><p>Offline • Pending • Conflict</p>
</div>
<div class="source" style="--slidev-code-font-size: 14px; --slidev-code-line-height: 1.4">
<div class="eyebrow">TaskListUiState.kt<span>Kotlin</span></div>

<<< @/snippets/TaskListUiState.kt#ui-state-udf {1|11-13}

</div>
</div>

<!--
Lời nói mẫu (~50s):
Code bên phải lấy trực tiếp từ TaskListUiState.kt.
Mọi trạng thái màn hình gom vào 1 data class bất biến TaskListUiState.
Riêng sự kiện hiện 1 lần (Snackbar) tách qua Channel + receiveAsFlow(): nếu nhét vào UiState thì xoay màn hình sẽ bị hiện lại Snackbar cũ.
-->

---

<div class="folio"><b>Android Offline-First</b><span>Kiến trúc ứng dụng</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Process Death & `SavedStateHandle`

<div class="columns">
  <div class="unit"><h2>Xoay màn hình</h2><p>ViewModel <strong>còn sống</strong> → giữ nguyên RAM</p></div>
  <div class="unit"><h2>Process Death (thiếu RAM)</h2><p>ViewModel <strong>bị hủy sạch</strong></p></div>
</div>

<div class="source" style="--slidev-code-font-size: 15px">
<div class="eyebrow">TaskListViewModel.kt<span>Kotlin</span></div>

<<< @/snippets/TaskListViewModel.kt#saved-state-handle {1|2}

</div>

<div class="insight"><strong>Room DB</strong> giữ dữ liệu lớn • <strong>SavedStateHandle</strong> giữ query / filter nhẹ</div>

<!--
Lời nói mẫu (~50s) + chuyển phần:
Phân biệt xoay màn hình (ViewModel sống) với Process Death (OS kill app khi thiếu RAM, ViewModel bay sạch).
Cách demo xử lý: dữ liệu nghiệp vụ nằm bền vững trong Room; trạng thái nhẹ như searchQuery, selectedFilter lưu qua savedStateHandle.getStateFlow(...).
Chuyển phần: "Đó là kiến trúc và tầng UI. Bên dưới Room lưu gì và xử lý xung đột thế nào? Em xin nhường lại cho bạn Thức trình bày Phần 2."
-->

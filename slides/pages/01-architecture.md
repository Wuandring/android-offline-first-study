---
layout: section
---

<div class="chapter">01</div>

# Ứng dụng lấy dữ liệu từ đâu?

<div class="question">Bạn đang ở tầng hầm, muốn xem và sửa danh sách việc cần làm</div><div class="byline">Tống Phúc Thiện · 24120141</div>

<!--
Thiện chuyển vào Phần 1: vì sao app di động không thể giả định lúc nào cũng có mạng ổn định, và kiến trúc Offline-First của Google giải quyết thế nào.
-->

---

<div class="folio"><b>Android Offline-First</b><span>Kiến trúc ứng dụng</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Thử tắt Wi-Fi rồi mở lại ứng dụng

| Cách thiết kế|Xem việc đã tải|Thêm việc khi mất mạng |
| :---|:---|:--- |
| Luôn gọi server|Phải chờ kết nối|Phải chờ kết nối |
| Chỉ lưu bản sao để đọc|Xem được bản cũ|Phải chờ kết nối |
| **Offline-First của nhóm**|Đọc từ điện thoại|Lưu ngay trên máy |

<div class="insight">Bạn có thể tiếp tục làm việc dù dữ liệu trên máy và server tạm thời khác nhau</div>

<!--
Lời nói mẫu (~50s):
Thực tế app hay mất mạng (thang máy, tầng hầm). Online-First mất mạng là quay tròn/lỗi. Cache-First khá hơn vì đọc lại được bản cũ nhưng không tạo/sửa được.
Offline-First đọc 100% từ Room DB, cho phép tạo/sửa/xóa offline rồi xếp hàng đồng bộ sau.
Đánh đổi: dữ liệu máy và server lệch nhau tạm thời (Eventual Consistency) để đổi lấy trải nghiệm tức thì.
-->

---

<div class="folio"><b>Android Offline-First</b><span>Kiến trúc ứng dụng</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Điều gì xảy ra khi bạn bấm Lưu?

<div class="columns"><div class="unit"><div class="eyebrow">01</div><h2>Giao diện</h2><p>Bạn nhập “Làm bài tập Android” rồi bấm Lưu</p></div><div class="unit"><div class="eyebrow">02</div><h2>Xử lý yêu cầu</h2><p>ViewModel gọi hàm thêm công việc trong ứng dụng</p></div><div class="unit"><div class="eyebrow">03</div><h2>Lưu dữ liệu</h2><p>Repository lưu vào Room và lên lịch gửi đến server</p></div></div>

<div class="insight">Mỗi phần phụ trách một việc nên nhóm có thể kiểm thử từng phần riêng</div>

<!--
Lời nói mẫu (~45s):
Chỉ từ trái sang phải trên sơ đồ:
- UI Compose quan sát ViewModel bằng collectAsStateWithLifecycle().
- Domain thuần Kotlin, không dính Android SDK/Room/Retrofit nên dễ test.
- OfflineFirstTaskRepository điều phối Room (tasks + outbox_operations), WorkManager và SyncEngine nói chuyện với API.
-->

---

<div class="folio"><b>Android Offline-First</b><span>Kiến trúc ứng dụng</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Danh sách trên màn hình lấy từ một nơi

<div class="pathway"><strong>Server</strong><span>→</span><strong>Room trên máy</strong><span>→</span><strong>Giao diện</strong></div><div class="columns"><div class="unit"><div class="eyebrow">01</div><h2>Khi mở ứng dụng</h2><p>Màn hình đọc danh sách đã lưu trong Room</p></div><div class="unit"><div class="eyebrow">02</div><h2>Khi có dữ liệu mới</h2><p>Ứng dụng cập nhật Room, rồi Flow báo cho màn hình vẽ lại</p></div></div>

<div class="insight">Room là nguồn dữ liệu duy nhất cho giao diện, còn gọi là Single Source of Truth (SSOT)</div>

<!--
Lời nói mẫu (~45s):
Sai lầm phổ biến là để UI vừa lấy API vừa lưu DB → sửa offline rồi pull API về rất dễ lệch/giật UI.
Với SSOT, UI chỉ subscribe một Flow duy nhất từ Room. Network chỉ ghi vào Room, Room tự phát ra danh sách mới cho UI.
Câu chốt: Network là nguồn đồng bộ, Room mới là nguồn hiển thị.
-->

---

<div class="folio"><b>Android Offline-First</b><span>Kiến trúc ứng dụng</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Màn hình cần nhớ những gì?

<div class="sample"><div class="explain"><h2>Trạng thái màn hình</h2><p>Danh sách, từ khóa và tình trạng mạng quyết định nội dung hiển thị</p><h2>Thông báo một lần</h2><p>Ứng dụng gửi thông báo “Đã lưu” qua Channel để tránh hiện lại khi xoay máy</p></div>
<div class="source">
<div class="eyebrow">TaskListUiState.kt<span>Kotlin</span></div>

```kotlin {2-3}
val tasks: List<Task> = emptyList()
val searchQuery: String = ""
val isOnline: Boolean = true
val isLoading: Boolean = true
```

</div>
</div>

<div class="insight">Dữ liệu đi xuống giao diện → thao tác của bạn quay về ViewModel (UDF)</div>

<!--
Lời nói mẫu (~50s):
Code bên phải lấy trực tiếp từ TaskListUiState.kt.
Mọi trạng thái màn hình gom vào 1 data class bất biến TaskListUiState.
Riêng sự kiện hiện 1 lần (Snackbar) tách qua Channel + receiveAsFlow(): nếu nhét vào UiState thì xoay màn hình sẽ bị hiện lại Snackbar cũ.
-->

---

<div class="folio"><b>Android Offline-First</b><span>Kiến trúc ứng dụng</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Xoay máy khác gì khi Android dừng ứng dụng?

| Tình huống|Điều gì xảy ra? |
| :---|:--- |
| Xoay màn hình|ViewModel thường vẫn giữ danh sách đang xem |
| Android dừng tiến trình|Dữ liệu chỉ nằm trong bộ nhớ sẽ mất |
| Quay lại màn hình cũ|Ứng dụng đọc lại công việc từ Room |
| Khôi phục ô tìm kiếm|SavedStateHandle có thể trả lại từ khóa khi Android khôi phục màn hình |

<div class="insight">Công việc cần được lưu lâu dài, còn từ khóa chỉ cần cho lần xem đang dở</div>

<!--
Lời nói mẫu (~50s) + chuyển phần:
Phân biệt xoay màn hình (ViewModel sống) với Process Death (OS kill app khi thiếu RAM, ViewModel bay sạch).
Cách demo xử lý: dữ liệu nghiệp vụ nằm bền vững trong Room; trạng thái nhẹ như searchQuery, selectedFilter lưu qua savedStateHandle.getStateFlow(...).
Chuyển phần: "Đó là kiến trúc và tầng UI. Bên dưới Room lưu gì và xử lý xung đột thế nào? Em xin nhường lại cho bạn Thức trình bày Phần 2."
-->

---
layout: section
---

<div class="chapter">05</div>

# Phần 5: Kịch bản Live Demo & Q&A Phản biện

<div class="question">Cùng xem một công việc đi từ điện thoại đến server như thế nào</div><div class="byline">Cả nhóm · 5 tình huống</div>

<!--
Mở ứng dụng và bảng theo dõi yêu cầu trên web cạnh nhau.
-->

---

<div class="folio"><b>Android Offline-First</b><span>Demo trên Android</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Kiến trúc Môi trường Live Demo

<div class="columns"><div class="unit"><div class="eyebrow">01</div><h2>Trên máy ảo Android</h2><p>Tạo và sửa công việc, xem nhãn trạng thái và số lệnh còn chờ</p></div><div class="unit"><div class="eyebrow">02</div><h2>Trên trình duyệt</h2><p>Theo dõi yêu cầu và mã phản hồi trên dashboard ngay trong slide</p></div></div><div class="pathway"><strong>Appetize</strong><span>→</span><strong>HTTPS</strong><span>→</span><strong>Node.js trên Render</strong></div>

<div class="insight">Trước khi thử, chờ đủ 5 công việc mẫu và kiểm tra Outbox đang trống</div>

<!--
Mở slide Đồng bộ trực tiếp rồi bấm Mở Android. App tự kết nối với Render. Dùng Sim Offline cho các ví dụ về Outbox và xung đột. Demo dừng tiến trình bằng adb cần máy ảo cục bộ.
-->

---

<div class="folio"><b>Android Offline-First</b><span>Demo trên Android</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Năm kịch bản kiểm chứng trên emulator

| Lần thử|Thao tác|Cùng quan sát |
| :---|:---|:--- |
| 01|Bật Giả lập Offline rồi tìm “Flow”|Room vẫn lọc được danh sách |
| 02|Tạo, sửa rồi xóa khi chưa gửi|Outbox trở về mức cũ |
| 03|Nhấn Home rồi khôi phục server|Theo dõi lượt gửi lại khi app ở nền |
| 04|Sửa cùng một việc ở hai nơi|Ứng dụng cho chọn bản cần giữ |
| 05|Gõ tìm kiếm rồi bật lỗi 500|Tìm được việc, lệnh gửi còn chờ |

<div class="insight">Đối chiếu số lệnh chờ trên điện thoại với từng yêu cầu server nhận được</div>

<!--
Dành khoảng 5 phút cho cả phần demo. Mở dashboard và Android cạnh nhau. Chọn Bình thường và bắt đầu khi Outbox trống. Dùng biểu tượng Wi-Fi trong app để giả lập mất mạng, giữ kết nối của máy đang chiếu. Nếu hết phút Appetize, có thể dùng APK trên điện thoại Android với cùng dashboard.
-->

---

<div class="folio"><b>Android Offline-First</b><span>Demo trên Android</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Demo 1 · Đọc dữ liệu khi mất mạng

<div class="columns"><div class="unit"><div class="eyebrow">01</div><h2>Tải dữ liệu</h2><p>Chờ 5 công việc mẫu hiện trên Android rồi chọn một tên để đối chiếu</p></div><div class="unit"><div class="eyebrow">02</div><h2>Giả lập Offline</h2><p>Bấm biểu tượng Wi-Fi trong app và giữ phiên Appetize đang chạy</p></div><div class="unit"><div class="eyebrow">03</div><h2>Tìm “Flow”</h2><p>Gõ từ khóa, chờ 300 ms rồi xóa để xem lại toàn bộ danh sách</p></div></div>

<div class="insight">Room vẫn trả kết quả khi ứng dụng không thể gọi API</div>

<!--
Em đã tải danh sách từ server một lần. Bây giờ em chặn kết nối của riêng ứng dụng để cả lớp vẫn xem được máy ảo. Khi em tìm “Flow”, Room lọc dữ liệu trên máy. Xóa từ khóa thì danh sách cũ hiện lại. Mình giữ chế độ offline cho lần thử tiếp theo.
-->

---

<div class="folio"><b>Android Offline-First</b><span>Demo trên Android</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Demo 2 · Gộp lệnh trong Outbox

<div class="columns"><div class="unit"><div class="eyebrow">01</div><h2>Tạo khi offline</h2><p>Thêm “Học Java” khi Outbox trống → có 1 lệnh CREATE</p></div><div class="unit"><div class="eyebrow">02</div><h2>Đổi tên</h2><p>Sửa thành “Học Kotlin” → vẫn chỉ có 1 lệnh CREATE</p></div><div class="unit"><div class="eyebrow">03</div><h2>Xóa trước khi gửi</h2><p>Xóa công việc vừa tạo rồi tắt Giả lập Offline và xem HTTP log</p></div></div>

<div class="insight">Outbox chuyển từ 0 → 1 → 1 → 0 • Không có yêu cầu ghi cho việc vừa xóa</div>

<!--
Em tạo một việc mới rồi sửa tên. Lúc này server chưa nhận việc đó nên chỉ cần giữ một lệnh tạo với tên mới nhất. Khi em xóa, ứng dụng bỏ cả việc lẫn lệnh tạo. Sau khi kết nối lại, có thể xuất hiện GET để tải danh sách. Điều cần kiểm tra là không có POST, PUT hay DELETE cho việc này.
-->

---

<div class="folio"><b>Android Offline-First</b><span>Demo trên Android</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Demo 3 · Gửi lại khi ứng dụng ở nền

<div class="columns"><div class="unit"><div class="eyebrow">01</div><h2>Tạo lỗi 500</h2><p>Tắt Giả lập Offline, bật Lỗi HTTP 500 trên web rồi tạo “Gửi từ nền”</p></div><div class="unit"><div class="eyebrow">02</div><h2>Nhấn Home</h2><p>Chờ POST 500 rồi nhấn Home của Android trên Appetize • Giữ tab mở</p></div><div class="unit"><div class="eyebrow">03</div><h2>Khôi phục server</h2><p>Chọn Bình thường trên web và theo dõi HTTP log trước khi trở lại app</p></div></div>

<div class="insight">Nếu POST 201 xuất hiện khi app vẫn ở nền, hãy kiểm tra chỉ có một việc mới</div>

<!--
Em giữ mạng của máy ảo hoạt động nhưng cho server tạm từ chối yêu cầu. Sau khi thấy POST 500, em nhấn Home trên máy ảo, giữ nguyên phiên và chuyển server về Bình thường. Nếu có POST 201 trước khi mở lại ứng dụng, ta quan sát được việc gửi lại ở nền. Thử nghiệm này không chứng minh tiến trình đã chết hay xác định riêng WorkManager là bên gửi. Nếu Android trì hoãn hoặc phiên sắp hết hạn, báo lớp là chưa quan sát được kết quả. Không đóng tab, không bấm Đồng bộ ngay.
-->

---

<div class="folio"><b>Android Offline-First</b><span>Demo trên Android</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Demo 4 · Hai người cùng sửa một việc

<div class="columns"><div class="unit"><div class="eyebrow">01</div><h2>Sửa trên máy</h2><p>Chọn một việc đã đồng bộ, bật Giả lập Offline rồi đổi tên thành “Học Java”</p></div><div class="unit"><div class="eyebrow">02</div><h2>Sửa trên web</h2><p>Ở đúng việc đó, bấm Sửa trên Server (Tạo Conflict) để tăng phiên bản</p></div><div class="unit"><div class="eyebrow">03</div><h2>Kết nối lại</h2><p>Tắt Giả lập Offline, xem PUT 409 rồi chọn Gộp cả hai phiên bản trong app</p></div></div>

<div class="insight">Đối chiếu hai tên sau khi gộp và kiểm tra lệnh PUT mới trả về 200</div>

<!--
Em đóng vai người thứ nhất sửa trên điện thoại. Nút sửa trên web đóng vai người thứ hai và thêm hậu tố phiên bản vào tên cũ. Khi điện thoại gửi bản sửa dựa trên phiên bản cũ, server trả về 409. Em cho cả lớp xem hai bản trước khi chọn Gộp. Ứng dụng gửi lại nội dung đã ghép. Chờ Outbox trống rồi mới sang demo 5.
-->

---

<div class="folio"><b>Android Offline-First</b><span>Demo trên Android</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Demo 5 · Phân biệt tìm kiếm cục bộ và lỗi HTTP 500

<div class="columns"><div class="unit"><div class="eyebrow">01</div><h2>Gõ “Flow”</h2><p>Room lọc danh sách trên máy sau khi bạn ngừng gõ 300 ms</p></div><div class="unit"><div class="eyebrow">02</div><h2>Bật lỗi 500</h2><p>Xóa từ khóa và tạo “Thử lại 500” • Lệnh vẫn nằm trong Outbox</p></div><div class="unit"><div class="eyebrow">03</div><h2>Khôi phục server</h2><p>Chọn “Bình thường” rồi chờ Worker tự gửi lại</p></div></div>

<div class="insight">Kết quả mong đợi → server có đúng một công việc mới và Outbox trở về 0</div>

<!--
Để chứng minh Worker tự thử lại, chờ thấy một lần POST lặp lại khi lỗi còn bật rồi khôi phục server. Không chuyển mạng, không bấm Đồng bộ ngay. Nếu có GET nền, phân biệt với tìm kiếm bằng việc không có từ khóa trong URL. Dùng TaskListViewModelTest để chứng minh số truy vấn tới repository, vì log HTTP không ghi các truy vấn Room. Nếu đã hết lượt, giải thích việc chạy mới khi bấm đồng bộ thủ công và trả server về Bình thường (0ms).
-->

---

<div class="folio"><b>Android Offline-First</b><span>Appetize · Mock Server</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Đồng bộ trực tiếp

<LiveDemo />

<!--
Mở dashboard trước để Render khởi động. Bấm Mở Android rồi đợi 5 công việc mẫu và Outbox trống. Chỉ cần vào Cài đặt nếu muốn đổi server.
-->

---

<div class="folio"><b>Android Offline-First</b><span>Demo trên Android</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Cảm ơn Thầy/Cô & Các bạn đã lắng nghe!

<div class="pathway"><strong>Room lưu trên máy</strong><span>→</span><strong>Outbox nhớ lệnh</strong><span>→</span><strong>Worker gửi khi có mạng</strong></div><div class="question">Cảm ơn các bạn đã lắng nghe!</div>

<!--
Kết thúc bằng việc đối chiếu dữ liệu trên điện thoại với server.

Tài liệu tham khảo
- https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work
- https://developer.android.com/develop/background-work/background-tasks/persistent/how-to/manage-work
- https://developer.android.com/tools/adb
-->

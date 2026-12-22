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
Mở slide Đồng bộ trực tiếp, sao chép URL server rồi mở Android. Dán URL trong Cài đặt, kiểm tra kết nối và lưu. Dùng Sim Offline cho các ví dụ về Outbox và xung đột. Demo dừng tiến trình bằng adb cần máy ảo cục bộ.
-->

---

<div class="folio"><b>Android Offline-First</b><span>Demo trên Android</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Năm kịch bản kiểm chứng trên emulator

| Lần thử|Thao tác|Cùng quan sát |
| :---|:---|:--- |
| 01|Tắt mạng rồi mở lại ứng dụng|Danh sách cũ vẫn còn |
| 02|Tạo, sửa rồi xóa khi chưa gửi|Outbox trở về mức cũ |
| 03|Đóng ứng dụng rồi bật mạng|Server nhận công việc mới |
| 04|Sửa cùng một việc ở hai nơi|Ứng dụng cho chọn bản cần giữ |
| 05|Gõ tìm kiếm rồi bật lỗi 500|Tìm được việc, lệnh gửi còn chờ |

<div class="insight">Đối chiếu số lệnh chờ trên điện thoại với từng yêu cầu server nhận được</div>

<!--
Dành 5 phút cho cả phần demo. Chạy server ở chế độ Bình thường (0ms). Mở app, chờ đủ 5 task mẫu và Outbox trống. Dùng cùng một lần tắt Wi-Fi và dữ liệu di động cho bước 1–3. Ở bước 4 chọn task mẫu đã đồng bộ, sửa trên web bằng nút “Sửa trên Server (Tạo Conflict)” trước khi kết nối lại app. Xử lý xong xung đột rồi sang bước 5.
-->

---

<div class="folio"><b>Android Offline-First</b><span>Demo trên Android</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Demo 3 · Tác vụ được gửi khi màn hình app đã đóng

<div class="columns"><div class="unit"><div class="eyebrow">01</div><h2>Tắt mạng</h2><p>Tắt Wi-Fi và dữ liệu di động rồi tạo “Gửi sau khi đóng app”</p></div><div class="unit"><div class="eyebrow">02</div><h2>Dừng tiến trình</h2><p>Về màn hình chính và dùng adb để dừng tiến trình nền</p></div><div class="unit"><div class="eyebrow">03</div><h2>Bật mạng lại</h2><p>Chờ server báo POST 201 rồi mới mở lại ứng dụng</p></div></div>

<div class="insight">Nếu server nhận đúng một công việc trước khi mở lại app, lượt gửi nền đã thành công</div>

<!--
Dùng adb shell am kill com.nhom4.offlinefirst rồi kiểm tra bằng adb shell pidof com.nhom4.offlinefirst. Chuẩn bị adb trong PATH và một emulator đã kết nối. Tắt Sim Offline, giữ server ở Bình thường (0ms). Nếu pidof vẫn trả PID, kiểm tra app đã ở nền và ngắt debugger rồi thử am kill lần nữa. Vuốt khỏi Recents không chứng minh tiến trình đã dừng. Chỉ kết luận thành công khi có log trước lúc mở lại app. Nếu Android trì hoãn, giữ web mở và quay lại kiểm tra sau, tránh bấm Đồng bộ ngay.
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
Mở dashboard và dùng cùng URL trong Cài đặt của app Android. Kiểm tra kết nối, lưu và đồng bộ. Đợi 5 công việc mẫu và Outbox trống.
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

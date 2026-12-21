---
layout: section
---

# Phần 4 · Đồng bộ nền và kiểm thử bất đồng bộ
**Bùi Phương Nam · WorkManager, tình huống biên và kiểm thử**

<!--
Nếu người dùng vừa lưu một tác vụ khi mất mạng rồi thoát ứng dụng, ai sẽ gửi tác vụ đó lên server? Theo dõi một lệnh CREATE từ lúc ghi Room đến khi nhận được phản hồi.
-->

---

# Sau khi ứng dụng bị tắt, điều gì còn lại?

<div class="grid grid-cols-3 gap-3 mt-6">
  <div class="bp-panel">
    <span class="bp-badge bp-badge-pending">01 · Lưu khi offline</span>
    <h2>Room giữ dữ liệu</h2>
    <p>Một giao dịch ghi cả tác vụ và lệnh <code>CREATE</code> vào Outbox. UI đọc lại từ Room và hiện “Chờ tạo mới”.</p>
  </div>
  <div class="bp-panel">
    <span class="bp-badge bp-badge-offline">02 · Tiến trình kết thúc</span>
    <h2>WorkManager giữ lịch</h2>
    <p>Coroutine trong <code>ApplicationScope</code> dừng. Yêu cầu đã lưu trong cơ sở dữ liệu của WorkManager vẫn còn sau khi tiến trình kết thúc hoặc máy khởi động lại.</p>
  </div>
  <div class="bp-panel">
    <span class="bp-badge bp-badge-synced">03 · Có mạng trở lại</span>
    <h2>Worker đọc Outbox</h2>
    <p>Khi Android cho phép chạy, <code>SyncWorker</code> gọi <code>SyncEngine</code>. Sau khi server xác nhận, Room ghi phiên bản mới và xóa lệnh đã gửi.</p>
  </div>
</div>

<div class="bp-callout mt-5">
  <strong>Thử ngay khi còn trong ứng dụng.</strong> Repository vừa lên lịch với WorkManager, vừa khởi chạy đồng bộ trong <code>ApplicationScope</code>. Hai lượt cùng đi qua một <code>Mutex</code>.
</div>

<!--
Room và WorkManager có hai cơ sở dữ liệu riêng. Nếu tiến trình dừng giữa lúc ghi Room và lúc lưu yêu cầu chạy ngay, lần đồng bộ định kỳ đã lên lịch có thể đọc lại Outbox. Doze có thể trì hoãn công việc. Demo dùng dừng tiến trình nền, tránh Force stop.
-->

---

# Khi nào SyncWorker yêu cầu thử lại?

<div class="grid grid-cols-12 gap-4 items-start">
<div class="col-span-7">

<<< @/snippets/SyncWorker.kt#sync-worker

</div>
<div class="col-span-5 space-y-3">
  <div class="bp-panel">
    <p><span class="bp-badge bp-badge-synced">success</span> Đã hoàn tất Push và Pull. Lỗi 409 đã xử lý được lưu thành xung đột để người dùng quyết định.</p>
    <p><span class="bp-badge bp-badge-pending">retry</span> Lỗi I/O, HTTP 408, 429 hoặc 5xx khi <code>runAttemptCount &lt; 5</code>.</p>
    <p><span class="bp-badge bp-badge-conflict">failure</span> Lỗi như HTTP 404 hoặc hết lượt thử lại. Lệnh gửi lỗi vẫn nằm trong Outbox.</p>
  </div>
  <div class="bp-callout">
    Lần đầu có chỉ số <strong>0</strong>. Nếu lỗi tạm thời kéo dài, WorkManager thử lại tối đa <strong>5 lần</strong>.
  </div>
</div>
</div>

<!--
OfflineFirstApp triển khai Configuration.Provider và truyền HiltWorkerFactory vào setWorkerFactory. Manifest dùng tools:node="remove" cho riêng androidx.work.WorkManagerInitializer để AndroidX Startup không khởi tạo WorkManager với cấu hình mặc định. Hilt cung cấp SyncEngine, WorkManager cung cấp Context và WorkerParameters. Khi worker bị hủy, CancellationException truyền ra ngoài doWork().
-->

---

# Hai lịch đồng bộ cùng chờ kết nối mạng

<div class="grid grid-cols-12 gap-4 items-start">
<div class="col-span-7">

<<< @/snippets/SyncScheduler.kt#sync-scheduler

</div>
<div class="col-span-5 space-y-3">
  <div class="bp-panel">
    <h2>Khi người dùng lưu</h2>
    <p><code>APPEND_OR_REPLACE</code> nối yêu cầu sau công việc đang chờ hoặc đang chạy. Nếu chuỗi đã thất bại hoặc bị hủy, yêu cầu mới bắt đầu chuỗi mới.</p>
    <span class="bp-badge bp-badge-pending">Backoff · 10 s → 20 s → 40 s …</span>
  </div>
  <div class="bp-panel">
    <h2>Khi ứng dụng khởi động</h2>
    <p><code>KEEP</code> giữ lịch định kỳ hiện có. Chu kỳ tối thiểu là 15 phút. Doze và điều kiện mạng có thể khiến lần chạy thực tế muộn hơn.</p>
    <span class="bp-badge bp-badge-offline">Backoff · 30 s → 60 s → 120 s …</span>
  </div>
  <div class="bp-callout"><code>CONNECTED</code> vẫn có thể gặp HTTP 500. Worker quyết định thử lại dựa trên kết quả gửi.</div>
</div>
</div>

<!--
Nếu chỉ dùng KEEP cho công việc một lần, một lệnh phát sinh sau khi worker đọc Outbox có thể phải đợi lịch định kỳ. REPLACE có thể hủy yêu cầu đang gửi. APPEND_OR_REPLACE cho phép thêm một lượt đọc tiếp theo. Thời gian backoff là mức chờ dự kiến của cùng một yêu cầu.
-->

---

# Một lệnh CREATE có thể được gửi hai lần

| Tình huống | Cách xử lý | Dấu hiệu cần kiểm tra |
| :--- | :--- | :--- |
| Mất phản hồi sau khi server tạo task | Gửi lại cùng UUID. Server trả bản ghi đã có. | Hai lần gọi, một task trên server |
| Sửa trong lúc gửi POST | So sánh với bản đã gửi, giữ nội dung mới và cập nhật phiên bản. | Outbox còn một lệnh UPDATE |
| Xóa trong lúc gửi POST | Ghi lại dấu xóa kèm phiên bản server vừa trả. | Outbox còn một lệnh DELETE |
| UI và Worker cùng gọi sync | Mutex tuần tự hóa hai lượt Push → Pull. | Lượt sau đọc lại Outbox, tránh gửi trùng |
| Worker nhận HTTP 500 | Giữ lệnh, ghi lỗi và yêu cầu thử lại nếu còn lượt. | Cùng mã lệnh cho tới khi gửi thành công |

<div class="bp-callout mt-4">
  <strong>Phân biệt hai bộ đếm.</strong> <code>retryCount</code> thuộc một lệnh Outbox. <code>runAttemptCount</code> thuộc một yêu cầu WorkManager, có thể xử lý nhiều lệnh.
</div>

<!--
Ví dụ mất phản hồi được kiểm tra bằng cách để API giả tạo task trước rồi ném CancellationException. Lượt sau gửi lại cùng UUID. Mock server trả 201 cho lần đầu và 200 khi gửi lại. Quy tắc này áp dụng cho POST, còn PUT dùng baseVersion và có thể nhận 409.
-->

---

# Kiểm chứng mốc 300 ms bằng thời gian ảo

<div class="grid grid-cols-12 gap-4 items-start">
<div class="col-span-5 space-y-3">
  <div class="bp-panel">
    <h2>Turbine theo dõi UI</h2>
    <p>Nhập <strong>W</strong>, sau 150 ms nhập <strong>Work</strong>. Ô tìm kiếm phản hồi ngay, trong khi danh sách vẫn giữ kết quả cũ.</p>
    <p><code>advanceTimeBy(300)</code> đưa đồng hồ tới hạn. <code>runCurrent()</code> chạy tác vụ đúng tại mốc đó. Repository chỉ nhận chuỗi rỗng ban đầu và <strong>Work</strong>.</p>
  </div>
  <div class="bp-panel">
    <h2>Robolectric kiểm tra phần nền</h2>
    <p>Room trong bộ nhớ cho phép đối chiếu Outbox trước và sau khi gửi. Kiểm tra riêng lịch chạy, cách Hilt tạo Worker và kết quả của <code>doWork()</code>.</p>
  </div>
</div>
<div class="col-span-7">

<<< @/snippets/TaskListViewModelTest.kt#turbine-flow-test

</div>
</div>

<!--
Thời gian ảo bắt đầu tính lại từ phím cuối cùng. Nếu debounce bị bỏ hoặc giảm xuống dưới 300 ms, danh sách truy vấn sẽ thay đổi quá sớm. Nếu tăng quá 300 ms thì sau runCurrent vẫn chưa có Work. Kiểm tra riêng việc dừng tiến trình thật và khôi phục mạng trên emulator ở demo số 3.
-->

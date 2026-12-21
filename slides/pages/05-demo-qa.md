---
layout: section
---

# Phần 5: Kịch bản Live Demo & Q&A Phản biện
**Trình diễn hệ thống `android-app` + `mock-server`**

<!--
Chuyển sang phần Demo trực tiếp và giải đáp câu hỏi phản biện.
-->

---

# Kiến trúc Môi trường Live Demo

```mermaid
flowchart LR
    EMU["Android Emulator<br/>OfflineFirst Tasks App<br/>(Room + WorkManager)"] <-->|"http://10.0.2.2:3000"| SRV["Node.js Mock Server<br/>Optimistic Lock (vN / 409)<br/>+ Fault Injection"]
    WEB["Trình duyệt Demo<br/>http://localhost:3000<br/>(Live Logs & Tạo Conflict)"] <-->|"Admin API"| SRV
```

<div class="grid grid-cols-2 gap-4 mt-4">
  <div class="bp-panel">
    <h2>Khởi động Mock Server</h2>
    <pre class="mt-2 text-xs"><code>cd mock-server
npm start
# Mở http://localhost:3000</code></pre>
  </div>
  <div class="bp-panel">
    <h2>Chạy Demo &amp; Kiểm thử Android</h2>
    <pre class="mt-2 text-xs"><code>cd android-app
./gradlew :app:testDebugUnitTest
# Hoặc Run App trên Pixel Emulator</code></pre>
  </div>
</div>

<!--
Mở sẵn trình duyệt tại http://localhost:3000 song song với Android Emulator để người xem thấy rõ HTTP Request Log nhảy theo thời gian thực.
-->

---

# Năm kịch bản kiểm chứng trên emulator

| # | Kịch bản | Thao tác | Kết quả quan sát |
| :-: | :--- | :--- | :--- |
| **1** | Đọc offline | Tải 5 task mẫu, tắt mạng thật, mở lại app. | Danh sách hiện từ Room dù không có mạng. |
| **2** | Gộp lệnh | Khi offline, tạo và sửa một task, rồi xóa nó. | UI cập nhật ngay. Số lệnh chờ tăng một, sau đó trở về mức cũ. |
| **3** | Đồng bộ nền | Tạo task mới khi mất mạng, dừng tiến trình nền, bật lại mạng. | Web nhận POST khi màn hình app vẫn đóng. |
| **4** | Xung đột | Khi app offline, sửa cùng task trên web và app. Bật mạng lại. | PUT trả 409. Chọn giữ bản local, lấy bản server hoặc gộp. |
| **5** | Tìm kiếm và thử lại | Gõ nhanh từ khóa, sau đó bật lỗi 500 và tạo task. | Tìm kiếm chạy trong Room. Lệnh tạo được giữ đến khi gửi thành công. |

<div class="bp-callout mt-4">
  Mở <strong>HTTP Request Log (Live)</strong> cạnh emulator. Đầu mỗi kịch bản, kiểm tra chế độ lỗi của server và số lệnh chờ trên app.
</div>

<!--
Dành 5 phút cho cả phần demo. Chạy server ở chế độ Bình thường (0ms). Mở app, chờ đủ 5 task mẫu và Outbox trống. Dùng cùng một lần tắt Wi-Fi và dữ liệu di động cho bước 1–3. Ở bước 4 chọn task mẫu đã đồng bộ, sửa trên web bằng nút “Sửa trên Server (Tạo Conflict)” trước khi kết nối lại app. Xử lý xong xung đột rồi sang bước 5.
-->

---

# Demo 3 · Tác vụ được gửi khi màn hình app đã đóng

<div class="grid grid-cols-2 gap-4 mt-4">
<div class="bp-panel">
  <h2>1 · Lưu khi mất kết nối</h2>
  <p>Tắt Wi-Fi và dữ liệu di động trên emulator. Tạo <strong>Gửi sau khi đóng app</strong>. Đợi nhãn <span class="bp-badge bp-badge-pending">Chờ tạo mới</span> và một lệnh trong Outbox.</p>
  <h2>2 · Đưa app về nền bằng Home</h2>

```sh
adb shell am kill com.nhom4.offlinefirst
adb shell pidof com.nhom4.offlinefirst
```

  <p>Khi <code>pidof</code> không trả PID, tiến trình đã dừng. Giữ nguyên màn hình Home.</p>
</div>
<div class="bp-panel">
  <h2>3 · Bật mạng, quan sát web</h2>
  <p>Chờ <code>POST /api/tasks</code> trả <span class="bp-badge bp-badge-synced">201</span> và tên task xuất hiện đúng một lần. Khi đó mới mở lại app để xem nhãn <strong>Đã đồng bộ</strong>.</p>
  <div class="bp-warn mt-4">
    <strong>Tránh Force stop.</strong> Dùng mạng thật vì nút Sim Offline chỉ tác động trong ứng dụng. Android quyết định lúc chạy Worker.
  </div>
</div>
</div>

<!--
Chuẩn bị adb trong PATH và một emulator đã kết nối. Tắt Sim Offline, giữ server ở Bình thường (0ms). Nếu pidof vẫn trả PID, kiểm tra app đã ở nền và ngắt debugger rồi thử am kill lần nữa. Vuốt khỏi Recents không chứng minh tiến trình đã dừng. Chỉ kết luận thành công khi có log trước lúc mở lại app. Nếu Android trì hoãn, giữ web mở và quay lại kiểm tra sau, tránh bấm Đồng bộ ngay.
-->

---

# Demo 5 · Phân biệt tìm kiếm cục bộ và lỗi HTTP 500

<div class="grid grid-cols-3 gap-3 mt-5">
  <div class="bp-panel">
    <span class="bp-badge bp-badge-offline">01 · Tìm kiếm</span>
    <h2>Gõ nhanh “Flow”</h2>
    <p>Danh sách lọc theo từ khóa sau 300 ms ngừng gõ. Web không nhận truy vấn tìm kiếm. Xóa từ khóa để thấy task sắp tạo.</p>
  </div>
  <div class="bp-panel">
    <span class="bp-badge bp-badge-conflict">02 · Lỗi HTTP 500</span>
    <h2>Tạo “Thử lại 500”</h2>
    <p>Giữ mạng bật, chọn <strong>Lỗi HTTP 500</strong> trên web rồi tạo task. Đối chiếu POST lỗi 500 với lệnh đang chờ trong Outbox.</p>
  </div>
  <div class="bp-panel">
    <span class="bp-badge bp-badge-synced">03 · Phục hồi</span>
    <h2>Chọn “Bình thường (0ms)”</h2>
    <p>Chờ Worker tự gửi lại. Kiểm tra POST thành công, server có đúng một task mới và số lệnh chờ trở về 0.</p>
  </div>
</div>

<div class="bp-callout mt-5">
  <strong>Đọc dấu thời gian trên log.</strong> Hai POST đầu có thể ở sát nhau vì ứng dụng và Worker cùng yêu cầu đồng bộ. Backoff 10 s → 20 s → 40 s áp dụng cho các lần thử lại của cùng một Worker.
</div>

<!--
Để chứng minh Worker tự thử lại, chờ thấy một lần POST lặp lại khi lỗi còn bật rồi khôi phục server. Không chuyển mạng, không bấm Đồng bộ ngay. Nếu có GET nền, phân biệt với tìm kiếm bằng việc không có từ khóa trong URL. Dùng TaskListViewModelTest để chứng minh số truy vấn tới repository, vì log HTTP không ghi các truy vấn Room. Nếu đã hết lượt, giải thích việc chạy mới khi bấm đồng bộ thủ công và trả server về Bình thường (0ms).
-->

---

# Bộ câu hỏi Phản biện (Q&A) thường gặp

<div class="grid grid-cols-2 gap-3 text-xs">
<div class="bp-panel">
  <h2>Q1: Vì sao cần cả ApplicationScope và WorkManager?</h2>
  <p><code>viewModelScope</code> bị hủy khi ViewModel được giải phóng. <code>ApplicationScope</code> cho phép tiếp tục khi đổi màn hình, nhưng cũng mất khi tiến trình dừng. WorkManager lưu lịch để lần chạy sau đọc lại Outbox.</p>
</div>
<div class="bp-panel">
  <h2>Q2: Nếu đang Pull API về mà user vừa sửa offline cùng dòng đó?</h2>
  <p>Trong <code>SyncEngine.pullRemoteAndMerge()</code>, hệ thống kiểm tra điều kiện <code>local.syncStatus == SYNCED</code> mới cho phép ghi đè. Các dòng <code>PENDING_*</code> hoặc <code>CONFLICT</code> giữ nguyên dữ liệu cục bộ trong bước Pull.</p>
</div>
<div class="bp-panel">
  <h2>Q3: Làm sao tránh gửi trùng dữ liệu khi WorkManager retry?</h2>
  <p>Client tự sinh <strong>UUID</strong> làm khóa chính ngay khi tạo ở Room. Mock Server xử lý <code>POST /api/tasks</code> theo cơ chế <strong>Idempotent</strong>: nếu UUID đã tồn tại thì trả về <code>200 OK</code> thay vì tạo bản ghi thứ 2.</p>
</div>
<div class="bp-panel">
  <h2>Q4: Tại sao <code>SyncEngine</code> lại xóa Outbox Op khi gặp HTTP 409?</h2>
  <p>Lỗi <code>409 Conflict</code> là lỗi nghiệp vụ không thể tự hết nếu gửi lại nguyên văn. Xóa khỏi hàng đợi Outbox và chuyển Task sang trạng thái <code>CONFLICT</code> (kèm <code>serverTask</code>) giúp chặn vòng lặp retry vô tận, chờ quyết định của người dùng.</p>
</div>
</div>

<!--
Nếu còn thời gian, mở docs/REPORT_OUTLINE.md để thảo luận thêm về Mutex và các loại Flow.
-->

---
layout: center
class: text-center
---

# Cảm ơn Thầy/Cô & Các bạn đã lắng nghe!

<div class="mt-4 bp-panel text-left text-sm max-w-2xl mx-auto">
  <strong>Tài liệu tham khảo chính thức:</strong>
  <ul class="mt-1.5 space-y-1">
    <li>Android Developers &mdash; <em>Build an offline-first app (Architecture Guide)</em></li>
    <li>Android Developers &mdash; <em>Best practices for coroutines in Android &amp; StateFlow</em></li>
    <li>Android Developers &mdash; <a href="https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work">WorkManager và backoff</a>, <a href="https://developer.android.com/develop/background-work/background-tasks/persistent/how-to/manage-work">unique work</a> và <a href="https://developer.android.com/tools/adb">adb</a></li>
    <li>Kotlin &amp; CashApp Turbine &mdash; <em>Testing Kotlin Flows on Android</em></li>
  </ul>
</div>

<div class="mt-5 text-sm text-slate-500">
  Mã nguồn Demo, Mock Server &amp; Slidev nằm trọn vẹn trong cùng 1 Monorepo để 4 thành viên review và mở rộng.
</div>

<!--
Kết thúc phần trình bày, mời thầy cô và các bạn đặt câu hỏi và chuyển sang màn hình Live Demo.
-->

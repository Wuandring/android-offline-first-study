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

# 5 Kịch bản Demo Ăn điểm trước Hội đồng

| # | Kịch bản | Thao tác trình diễn | Điều cần chỉ cho người xem thấy |
| :-: | :--- | :--- | :--- |
| **1** | **Offline Read (SSOT)** | Bật Wifi/Offline toggle hoặc tắt mạng, tắt mở lại app | Dữ liệu vẫn tải đầy đủ từ Room ngay lập tức |
| **2** | **Optimistic UI + Outbox** | Đang Offline: thêm mới &amp; sửa 1 task | UI hiện ngay với badge <span class="bp-badge bp-badge-pending">Chờ đồng bộ</span>; tạo rồi xóa ngay không tốn API |
| **3** | **WorkManager bền bỉ** | Tắt mạng thật trên Emulator, tạo/sửa task &rarr; **Kill hẳn app** &rarr; Bật lại mạng | Xem Live Log trên `localhost:3000` thấy `POST/PUT` vẫn tự chạy dù app đang tắt *(không dùng nút Sim Offline)* |
| **4** | **Conflict Resolution (409)** | Trên Web bấm *"Sửa trên Server"*; trên App sửa cùng task khi Offline &rarr; Bật mạng | Server trả `409`; App hiện badge <span class="bp-badge bp-badge-conflict">Xung đột</span> và hộp thoại chọn Keep Local / Keep Server / Merge |
| **5** | **Reactive Flow &amp; Fault** | Gõ tìm kiếm nhanh; bật chế độ *"Lỗi HTTP 500"* trên Web | `debounce(300ms)` chỉ query **Room local** 1 lần *(không gửi request search lên server)*; Worker tự retry theo Exponential Backoff |

<!--
Mỗi thành viên nên tập duyệt trước 5 kịch bản này (đặc biệt kịch bản 3 và 4 vì đây là 2 điểm sáng kỹ thuật lớn nhất của hệ thống).
-->

---

# Bộ câu hỏi Phản biện (Q&A) thường gặp

<div class="grid grid-cols-2 gap-3 text-xs">
<div class="bp-panel">
  <h2>Q1: Tại sao không dùng <code>GlobalScope</code> hay <code>viewModelScope</code> để sync?</h2>
  <p><code>viewModelScope</code> bị hủy ngay khi user thoát màn hình, làm đứt ngang request. <code>GlobalScope</code> không quản lý được vòng đời và làm treo Unit Test. Nhóm dùng <code>@ApplicationScope</code> (<code>SupervisorJob</code>) kết hợp <code>WorkManager</code> để đảm bảo chạy bền bỉ.</p>
</div>
<div class="bp-panel">
  <h2>Q2: Nếu đang Pull API về mà user vừa sửa offline cùng dòng đó?</h2>
  <p>Trong <code>SyncEngine.pullRemoteAndMerge()</code>, hệ thống kiểm tra điều kiện <code>local.syncStatus == SYNCED</code> mới cho phép ghi đè. Các dòng <code>PENDING_*</code> hoặc <code>CONFLICT</code> luôn được bảo vệ tuyệt đối.</p>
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
4 câu hỏi sát sườn nhất. Tài liệu docs/REPORT_OUTLINE.md còn có thêm các câu Q5, Q6 về Mutex vs synchronized và StateFlow vs SharedFlow.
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
    <li>Android Developers &mdash; <em>Persistent work with WorkManager &amp; HiltWorker</em></li>
    <li>Kotlin &amp; CashApp Turbine &mdash; <em>Testing Kotlin Flows on Android</em></li>
  </ul>
</div>

<div class="mt-5 text-sm text-slate-500">
  Mã nguồn Demo, Mock Server &amp; Slidev nằm trọn vẹn trong cùng 1 Monorepo để 4 thành viên review và mở rộng.
</div>

<!--
Kết thúc phần trình bày, mời thầy cô và các bạn đặt câu hỏi và chuyển sang màn hình Live Demo.
-->

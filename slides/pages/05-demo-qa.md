---
layout: section
---

# Phần 5: Live Demo & Q&A
**Samsung Galaxy A53 + Mock Server (`localhost:3000`)**

<!--
Chuyển sang Live Demo trực tiếp trên điện thoại thật kết nối Web Control Panel http://localhost:3000.
-->

---

# Môi trường Live Demo

```mermaid
flowchart LR
    PHONE["Điện thoại thật<br/>OfflineFirst Tasks"] <-->|"Wi-Fi LAN / USB"| SRV["Node.js Mock Server<br/>Optimistic Lock 409"]
    WEB["Trình duyệt<br/>localhost:3000"] <-->|"Admin API"| SRV
```

<div class="grid grid-cols-2 gap-5 mt-5">
  <div class="bp-panel">
    <h2>1 — Mock Server</h2>
    <pre class="mt-1.5 text-xs"><code>cd mock-server && npm start</code></pre>
  </div>
  <div class="bp-panel">
    <h2>2 — Điện thoại (⚙️)</h2>
    <pre class="mt-1.5 text-xs"><code>Wi-Fi: http://192.168.x.x:3000/
USB:   adb reverse tcp:3000 tcp:3000</code></pre>
  </div>
</div>

<!--
App đã có nút ⚙️ đổi Server URL ngay trong app mà không cần build lại. Khuyên dùng Wi-Fi khi demo rút cáp (đặc biệt kịch bản 3); dự phòng cáp USB nếu Wi-Fi trường chặn LAN.
-->

---

# 5 kịch bản Live Demo

| # | Kịch bản | Thấy gì là OK? |
| :-: | :--- | :--- |
| **1** | **Offline Read** | Tắt mạng, tắt mở app → vẫn đủ data từ Room |
| **2** | **Outbox & Coalescing** | Tạo/sửa offline → hiện badge • tạo rồi xóa → 0 API call |
| **3** | **WorkManager bền bỉ** | Tắt Wi-Fi thật, sửa, **kill app**, bật Wi-Fi → web tự nhận |
| **4** | **Conflict HTTP 409** | Web sửa trước, app sửa offline → hộp thoại 3 lựa chọn |
| **5** | **HTTP 500 & Debounce** | `500` giữ lệnh + retry thưa dần • search lọc mượt local |

<!--
Lưu ý khi demo:
- Kịch bản 3: BẮT BUỘC tắt Wi-Fi thật trên điện thoại (không dùng nút Sim Offline trong app).
- Kịch bản 5: Tách riêng 2 thao tác: bật Lỗi HTTP 500 để xem retry 10s -> 20s...; còn debounce(300ms) chỉ lọc trong Room local (không có log search trên web).
-->

---

# Q&A phản biện nhanh

<div class="grid grid-cols-2 gap-4 mt-4">
<div class="bp-panel">
  <h2>1 — Vì sao không dùng <code>GlobalScope</code>?</h2>
  <p>Rò rỉ vòng đời • không inject <code>TestDispatcher</code> được</p>
</div>
<div class="bp-panel">
  <h2>2 — Đang Pull mà user vừa sửa offline?</h2>
  <p>Safe Pull chỉ đè dòng <code>SYNCED</code> • Push check snapshot</p>
</div>
<div class="bp-panel">
  <h2>3 — Retry có tạo bản ghi trùng không?</h2>
  <p>Không &mdash; client tự sinh UUID → <code>POST</code> idempotent</p>
</div>
<div class="bp-panel">
  <h2>4 — Sao xóa Outbox khi gặp 409?</h2>
  <p>Chặn retry vô tận → đợi user chọn hướng xử lý</p>
</div>
</div>

<!--
Câu hỏi mở rộng (nếu bị hỏi):
- Mutex vs synchronized: synchronized khóa cứng OS thread và không gọi suspend function được; Mutex chỉ suspend coroutine đang chờ.
- StateFlow vs Channel: StateFlow giữ giá trị hiện tại và conflate (phù hợp UI State); Channel/SharedFlow replay=0 phù hợp sự kiện 1 lần (Snackbar, Navigation).
- Lên production cần thêm gì: OAuth2/token refresh, HTTPS, pagination/delta sync (updatedSince), database thật phía server.
-->

---
layout: center
class: text-center
---

# Cảm ơn Thầy/Cô &amp; Các bạn!

<div class="mt-5 text-slate-600 text-base">
  Tài liệu: Android Offline-First Guide &bull; Coroutines &amp; WorkManager Docs &bull; CashApp Turbine
</div>

<!--
Mời thầy/cô và các bạn đặt câu hỏi.
-->

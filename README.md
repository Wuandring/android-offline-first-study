# Android Offline-First & Advanced Async Architecture (Nhóm 4)

Monorepo phục vụ chuyên đề nâng cao: **"Thiết kế kiến trúc ứng dụng Android Offline-First và xử lý bất đồng bộ nâng cao với Jetpack Architecture Components"**.

## Cấu trúc Monorepo

```text
android-offline-first-study/
├── android-app/        # Ứng dụng Android Demo (Compose, Room, Hilt, Coroutines/Flow, WorkManager)
├── mock-server/        # Node.js Mock Backend (Optimistic Locking 409 + Fault Injection + Web UI)
├── slides/             # Slidev Deck (nhúng trực tiếp code Kotlin thật từ android-app)
├── docs/               # Đề cương báo cáo chi tiết (REPORT_OUTLINE.md)
├── TEAM_REVIEW_GUIDE.md# Hướng dẫn review & chỉnh sửa cho 4 thành viên
└── README.md
```

---

## Yêu cầu môi trường

* **Android Studio** (khuyến nghị bản mới nhất hỗ trợ AGP 9.1+ / JDK 17+)
* **Android SDK** (đã cấu hình trong `android-app/local.properties`)
* **Node.js `>= 22.22`** (đã kiểm tra tốt trên Node 24) + `npm`

---

## 1. Chạy Mock Server & Web Control Panel (`mock-server/`)

```powershell
cd mock-server
npm start
```

* Mở trình duyệt tại `http://localhost:3000` để xem dữ liệu trên server, live HTTP logs, giả lập lỗi mạng (`500`, `Flaky 50%`, `Delay 1.5s`) và bấm **"Sửa trên Server (Tạo Conflict)"**.
* Android Emulator kết nối tới server qua `http://10.0.2.2:3000/`.
* Chạy test cho Mock Server:

```powershell
cd mock-server
npm test
```

---

## 2. Chạy Android Demo & Unit Tests (`android-app/`)

* **Mở bằng Android Studio:** Chọn `File -> Open` và trỏ trực tiếp vào thư mục `android-app/` (không mở thư mục root).
* **Chạy bằng dòng lệnh (PowerShell):**

```powershell
cd android-app
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

* APK debug được xuất ra tại: `android-app/app/build/outputs/apk/debug/app-debug.apk`.
* Báo cáo Unit Test HTML tại: `android-app/app/build/reports/tests/testDebugUnitTest/index.html`.

---

## 3. Chạy & Build Slide thuyết trình (`slides/`)

```powershell
cd slides
npm install
npm run dev
```

* Mở `http://localhost:3030` để xem slide và presenter notes (`P` để mở Presenter Mode).
* Lệnh `npm run dev` và `npm run build` tự động chạy `npm run sync:snippets` (`scripts/sync-snippets.mjs`) để đồng bộ các file Kotlin có thẻ `// #region` từ `android-app/` vào `slides/snippets/` (được gitignore), đảm bảo code trên slide luôn khớp 100% với code biên dịch thật.
* Build bản tĩnh để deploy GitHub Pages:

```powershell
cd slides
npm run build
```

---

## 4. Hướng dẫn diễn tập 5 kịch bản Live Demo

1. **Offline Read (SSOT):** Mở app khi có mạng để tải 5 seed tasks, sau đó bật nút **Sim Offline** (biểu tượng Wi-Fi trên TopBar) hoặc tắt mạng thiết bị, đóng mở lại app &rarr; dữ liệu vẫn hiển thị đầy đủ từ Room.
2. **Optimistic UI + Outbox + Coalescing:** Khi đang Offline, tạo task mới và sửa 1 task &rarr; UI cập nhật tức thì với badge *Chờ đồng bộ*. Nếu tạo 1 task mới rồi xóa ngay khi vẫn offline, cả task và outbox op được dọn sạch mà không tốn API call.
3. **Background Sync bền bỉ (WorkManager):** Tạo/sửa task khi đang Offline &rarr; **Kill hẳn app** (vuốt tắt khỏi Recent Apps) &rarr; Bật lại mạng &rarr; Quan sát **HTTP Request Log** trên `http://localhost:3000` thấy `WorkManager` vẫn tự động gửi `POST/PUT` lên server.
4. **Conflict Resolution (HTTP 409):** Trên Web `http://localhost:3000`, bấm **"Sửa trên Server (Tạo Conflict)"** ở 1 task. Trên Android app (đang Offline), sửa chính task đó rồi bật mạng lại &rarr; Server trả `409 Conflict`, app hiện nút **Giải quyết xung đột** cho phép chọn *Gộp cả hai / Giữ Local / Lấy Server*.
5. **Reactive Flow & Fault Tolerance:** Gõ nhanh vào thanh tìm kiếm (`debounce(300ms)` + `flatMapLatest` không query thừa); bật chế độ **Lỗi HTTP 500** trên Web Control Panel để thấy Outbox giữ nguyên lệnh và `SyncWorker` retry theo **Exponential Backoff**.

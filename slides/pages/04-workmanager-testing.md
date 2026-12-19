---
layout: section
---

# Phần 4: Đồng bộ nền bền bỉ (WorkManager), Edge Cases & Kiểm thử
**Phụ trách: Thành viên 4 (Background Work & QA)**

<!--
TV 4 trình bày Phần 4: Đảm bảo đồng bộ không bị chết khi người dùng tắt app hoặc máy vào Doze Mode bằng WorkManager, cách xử lý các tình huống biên và chiến lược Unit Test toàn diện.
-->

---

# Tại sao đồng bộ nền bắt buộc phải dùng WorkManager?

<div class="grid grid-cols-2 gap-4 mt-2">
<div class="bp-panel">
  <h2>Hạn chế của Coroutine thuần (<code>ApplicationScope</code>)</h2>
  <ul class="mt-1.5 space-y-1.5">
    <li>App bị OS <strong>kill process</strong> khi xuống nền hoặc hết RAM &rarr; Coroutine biến mất hoàn toàn.</li>
    <li>Vào <strong>Doze Mode / App Standby</strong> &rarr; OS cắt mạng và đóng băng CPU của app.</li>
    <li>Không tự nhớ lịch để thức dậy khi máy có Wi-Fi/4G trở lại.</li>
  </ul>
</div>
<div class="bp-panel" style="border-color: var(--bp-teal);">
  <h2>Sức mạnh của <code>WorkManager</code></h2>
  <ul class="mt-1.5 space-y-1.5">
    <li><strong>Bền bỉ (Persistent):</strong> Lưu lịch công việc vào SQLite nội bộ của WorkManager; sống sót qua app kill và cả <strong>reboot máy</strong>.</li>
    <li><strong>Tôn trọng pin &amp; hệ điều hành:</strong> Tự động chạy qua <code>JobScheduler</code> khi thỏa <code>Constraints</code> (<code>NetworkType.CONNECTED</code>).</li>
    <li><strong>Hỗ trợ sẵn Backoff:</strong> Chỉ cần trả về <code>Result.retry()</code> là tự động lùi thời gian theo cấp số nhân.</li>
  </ul>
</div>
</div>

<!--
Kết luận phối hợp: ApplicationScope dùng để sync TỨC THÌ khi app đang mở; WorkManager là chốt chặn bảo đảm chắc chắn (guaranteed execution) kể cả khi user vừa sửa offline rồi vuốt tắt app ngay lập tức!
-->

---

# Triển khai `SyncWorker` với `@HiltWorker` & Lưu ý Manifest

<div class="grid grid-cols-12 gap-4 items-start">
<div class="col-span-7">

<<< @/snippets/SyncWorker.kt#sync-worker

</div>
<div class="col-span-5 space-y-2.5">
  <div class="bp-panel">
    <h2>Quy tắc 3 kết quả của <code>doWork()</code></h2>
    <ul class="mt-1 space-y-1">
      <li><span class="bp-badge bp-badge-synced">Result.success()</span> Push &amp; Pull hoàn tất (kể cả khi phát hiện 409 Conflict để UI xử lý).</li>
      <li><span class="bp-badge bp-badge-pending">Result.retry()</span> Lỗi tạm thời (<code>IOException</code>, HTTP 5xx) &amp; <code>runAttemptCount &lt; 5</code>.</li>
      <li><span class="bp-badge bp-badge-conflict">Result.failure()</span> Vượt số lần thử hoặc lỗi 4xx không thể tự phục hồi.</li>
    </ul>
  </div>
  <div class="bp-warn text-xs">
    <strong>Pitfall hay gặp:</strong> Khi dùng <code>HiltWorkerFactory</code>, bắt buộc phải xóa <code>WorkManagerInitializer</code> mặc định trong <code>AndroidManifest.xml</code> (<code>tools:node="remove"</code>), nếu không app sẽ crash khi Worker khởi tạo vì thiếu constructor 0 tham số!
  </div>
</div>
</div>

<!--
Nhắc lại lỗi Manifest rất hay gặp khi cấu hình HiltWorker: phải tắt androidx.startup WorkManagerInitializer và implement Configuration.Provider trong OfflineFirstApp.
-->

---

# Lập lịch thông minh: `Constraints`, `ExistingWorkPolicy` & `Backoff`

<div class="grid grid-cols-12 gap-4 items-start">
<div class="col-span-7">

<<< @/snippets/SyncScheduler.kt#sync-scheduler

</div>
<div class="col-span-5 space-y-2.5">
  <div class="bp-panel">
    <h2>Tại sao dùng <code>APPEND_OR_REPLACE</code>?</h2>
    <ul class="mt-1 space-y-1.5">
      <li><code>KEEP</code>: Có thể bỏ lỡ thao tác sửa mới nếu worker cũ đang chạy dở.</li>
      <li><code>REPLACE</code>: Hủy ngang worker đang sync &rarr; dễ lặp lại request chưa commit.</li>
      <li><code>APPEND_OR_REPLACE</code>: Chờ worker hiện tại chạy xong rồi chạy nối tiếp một lượt mới (nếu lỗi trước đó thì thay thế).</li>
    </ul>
  </div>
  <div class="bp-callout text-xs">
    Kết hợp <strong>OneTimeWorkRequest</strong> (reactive khi user thao tác) và <strong>PeriodicWorkRequest</strong> (15 phút/lần với policy <code>KEEP</code>) để không bao giờ sót đồng bộ.
  </div>
</div>
</div>

<!--
Giải thích sự khác nhau giữa KEEP, REPLACE và APPEND_OR_REPLACE trong WorkManager. PeriodicWork tối thiểu 15 phút theo quy định của Android OS.
-->

---

# Xử lý các Tình huống biên (Edge Cases) trong Thực tế

| Tình huống biên | Rủi ro nếu xử lý kém | Giải pháp trong kiến trúc Nhóm 4 |
| :--- | :--- | :--- |
| **User tắt app ngay sau khi sửa offline** | Coroutine bị hủy, dữ liệu kẹt mãi ở máy | Lưu `@Transaction` vào Outbox + `WorkManager` tiếp quản khi có mạng |
| **Rớt mạng giữa lúc đang Push Outbox** | Mất thứ tự hoặc tạo trùng bản ghi | `CREATE` gửi **client UUID idempotent**, `SyncWorker` trả `Result.retry()` |
| **Đang sync mà user tiếp tục sửa bản ghi đó** | Ghi đè mất phần user vừa sửa ở bước Push hoặc Pull | `pushOperation()` đối chiếu snapshot trước khi commit &amp; `pullRemoteAndMerge()` chỉ ghi đè dòng `SYNCED` |
| **Nhiều nguồn cùng gọi Sync một lúc** | Race condition, double-push lên server | `syncMutex.withLock` tuần tự hóa toàn bộ chu kỳ Push &rarr; Pull |
| **Xoay màn hình / Process Death** | Mất từ khóa tìm kiếm, reload DB, lặp Snackbar | `WhileSubscribed(5_000)` + `SavedStateHandle` + `Channel` Event |

<!--
Slide tổng hợp các tình huống thực tế mà giảng viên thường hỏi khi phản biện bài toán Offline-First.
-->

---

# Tháp Kiểm thử Bất đồng bộ & Offline-First (`src/test`)

<div class="grid grid-cols-12 gap-4 items-start">
<div class="col-span-5 space-y-2">
  <div class="bp-panel">
    <h2>Bộ công cụ kiểm thử chuẩn</h2>
    <ul class="mt-1 space-y-1.5">
      <li><strong><code>StandardTestDispatcher</code> + <code>runTest</code>:</strong> Điều khiển thời gian ảo (<code>advanceTimeBy(301)</code>) để test <code>debounce</code> tức thì, không dùng <code>Thread.sleep</code>.</li>
      <li><strong><code>Turbine</code> (<code>flow.test {}</code>):</strong> Khẳng định chính xác từng item được phát ra từ <code>StateFlow</code> &amp; <code>Channel</code>.</li>
      <li><strong>Room <code>inMemoryDatabaseBuilder</code> + Robolectric:</strong> Test truy vấn thật, <code>@Transaction</code>, 409 Conflict và Pull Merge.</li>
      <li><strong><code>TestListenableWorkerBuilder</code>:</strong> Test trực tiếp <code>SyncWorker.doWork()</code> cho <code>success / retry / failure</code>.</li>
    </ul>
  </div>
</div>
<div class="col-span-7">

<<< @/snippets/TaskListViewModelTest.kt#turbine-flow-test

</div>
</div>

<!--
Giới thiệu bài test Turbine thực tế trong TaskListViewModelTest.kt: dùng virtual time của runTest để test debounce(300ms) mà tổng thời gian chạy chỉ mất vài mili-giây.
-->

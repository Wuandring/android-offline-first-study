---
layout: section
---

# Phần 4: WorkManager & Testing
**Bùi Phương Nam (24120502)**

<!--
Nam trình bày Phần 4: đồng bộ nền bền bỉ bằng WorkManager, các tình huống biên và chiến lược kiểm thử.
-->

---

# Vì sao bắt buộc cần `WorkManager`?

<div class="grid grid-cols-2 gap-6 mt-5">
<div class="bp-panel">
  <h2>Coroutine thuần</h2>
  <ul class="mt-2 space-y-2">
    <li>App kill → <strong>mất sạch</strong></li>
    <li>Doze Mode → đóng băng</li>
    <li>Không tự nhớ lịch khi có mạng</li>
  </ul>
</div>
<div class="bp-panel" style="border-color: var(--bp-teal);">
  <h2><code>WorkManager</code></h2>
  <ul class="mt-2 space-y-2">
    <li>Lưu SQLite (sống qua <strong>kill / reboot</strong>)</li>
    <li>Chạy khi thỏa <code>Constraints</code></li>
    <li>Tích hợp sẵn <strong>Backoff retry</strong></li>
  </ul>
</div>
</div>

<!--
Phối hợp: ApplicationScope sync tức thì khi app mở; WorkManager đảm bảo chắc chắn (guaranteed execution) kể cả khi user vừa sửa offline rồi vuốt tắt app ngay.
-->

---

# `SyncWorker` (`@HiltWorker`)

<div class="grid grid-cols-12 gap-5 items-start mt-2">
<div class="col-span-7">

<<< @/snippets/SyncWorker.kt#sync-worker

</div>
<div class="col-span-5 space-y-3">
  <div class="bp-panel">
    <h2>3 kết quả <code>doWork()</code></h2>
    <ul class="mt-1.5 space-y-1.5">
      <li><span class="bp-badge bp-badge-synced">success()</span> Xong (kể cả 409)</li>
      <li><span class="bp-badge bp-badge-pending">retry()</span> Lỗi mạng/5xx (&lt;5 lần)</li>
      <li><span class="bp-badge bp-badge-conflict">failure()</span> Quá 5 lần / lỗi 4xx</li>
    </ul>
  </div>
  <div class="bp-warn text-xs">
    Phải xóa <code>WorkManagerInitializer</code> trong Manifest (<code>tools:node="remove"</code>).
  </div>
</div>
</div>

<!--
Nếu quên tắt WorkManagerInitializer mặc định trong AndroidManifest.xml khi dùng HiltWorkerFactory, app sẽ crash lúc khởi tạo Worker vì thiếu constructor 0 tham số.
-->

---

# Lập lịch (`Constraints` & Policy)

<div class="grid grid-cols-12 gap-5 items-start mt-2">
<div class="col-span-7">

<<< @/snippets/SyncScheduler.kt#sync-scheduler

</div>
<div class="col-span-5 space-y-3">
  <div class="bp-panel">
    <h2><code>ExistingWorkPolicy</code></h2>
    <ul class="mt-1.5 space-y-1.5">
      <li><code>KEEP</code>: dễ sót sửa mới</li>
      <li><code>REPLACE</code>: dễ cắt ngang request</li>
      <li><code>APPEND_OR_REPLACE</code>: <strong>chọn</strong></li>
    </ul>
  </div>
  <div class="bp-callout text-xs">
    OneTime (ngay) + Periodic (<strong>15 phút</strong>) + Backoff <strong>10s → 20s → 40s…</strong>
  </div>
</div>
</div>

<!--
PeriodicWorkRequest tối thiểu 15 phút theo Android OS. Kết hợp OneTimeWorkRequest (khi có thao tác) và PeriodicWorkRequest (giữ nhịp 15 phút) để không bỏ sót lệnh.
-->

---

# Tình huống biên (Edge Cases)

| Tình huống | Giải pháp |
| :--- | :--- |
| Tắt app ngay sau khi sửa offline | `@Transaction` Outbox + `WorkManager` |
| Rớt mạng giữa lúc Push | Client UUID idempotent + `Result.retry()` |
| Sửa tiếp lúc đang Push / Pull | Đối chiếu snapshot + chỉ đè `SYNCED` |
| Nhiều nguồn gọi Sync cùng lúc | `syncMutex.withLock` |
| Xoay màn hình / Process Death | `WhileSubscribed(5_000)` + `SavedStateHandle` |

<!--
Bảng tổng hợp 5 tình huống biên giảng viên rất hay hỏi khi phản biện.
-->

---

# Kiểm thử bất đồng bộ (`22/22` pass)

<div class="grid grid-cols-12 gap-5 items-start mt-2">
<div class="col-span-5">
  <div class="bp-panel">
    <h2>Bộ công cụ</h2>
    <ul class="mt-2 space-y-2">
      <li><strong><code>runTest</code> + Virtual Time</strong></li>
      <li><strong><code>Turbine</code></strong> (<code>flow.test {}</code>)</li>
      <li><strong>Robolectric</strong> + Room In-Memory</li>
      <li><strong><code>TestListenableWorkerBuilder</code></strong></li>
    </ul>
  </div>
</div>
<div class="col-span-7">

<<< @/snippets/TaskListViewModelTest.kt#turbine-flow-test

</div>
</div>

<!--
Tổng hợp: Android unit test 22/22 pass (SyncEngineTest: 9, TaskListViewModelTest: 4, OfflineFirstTaskRepositoryTest: 3, SyncWorkerTest: 3, ServerEndpointStoreTest: 3) và Mock Server node:test 5/5 pass.
-->

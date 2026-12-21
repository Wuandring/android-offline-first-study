---
layout: section
---

# Phần 3: Coroutines & Flow
**Phan Ngọc Thức (24120228 &mdash; Nhóm trưởng)**

<!--
Thức trình bày Phần 3: Structured Concurrency, xử lý ngoại lệ, Mutex, Flow operators và callbackFlow.
-->

---

# Structured Concurrency & Scope

```mermaid
flowchart LR
    APP["@ApplicationScope<br/>SupervisorJob"] --> SYNC["Ghi / Sync Server<br/>(không hủy khi rời màn hình)"]
    VM["viewModelScope"] --> UIFLOW["Flow UI / Search"]
    LIFE["repeatOnLifecycle(STARTED)"] --> COLLECT["Collect StateFlow"]
```

<div class="bp-callout mt-6 text-center">
  <strong>Không dùng <code>GlobalScope</code></strong> &mdash; inject <code>@ApplicationScope</code> để quản lý vòng đời &amp; dễ test.
</div>

<!--
Vì sao không dùng viewModelScope cho ghi/sync? User nhấn Lưu rồi Back là request bị cắt ngang.
Vì sao không dùng GlobalScope? Không kiểm soát vòng đời và làm treo/rò rỉ unit test.
-->

---

# `SupervisorJob` & `CancellationException`

<div class="grid grid-cols-2 gap-6 mt-4">
<div class="bp-panel">
  <h2><code>Job</code> vs <code>SupervisorJob</code></h2>
  <ul class="mt-2 space-y-2">
    <li><strong><code>Job</code>:</strong> 1 con lỗi → sập cả cha &amp; anh em</li>
    <li><strong><code>SupervisorJob</code>:</strong> cô lập lỗi từng nhánh</li>
  </ul>
</div>
<div class="bp-warn">
  <h2>Đừng nuốt <code>CancellationException</code></h2>
  <pre class="mt-2 p-2 bg-white rounded text-xs"><code>catch (e: CancellationException) {
    throw e
}</code></pre>
</div>
</div>

<!--
Nuốt CancellationException làm coroutine chạy ngầm mãi dù đã bị hủy (hao pin/RAM). App demo rethrow tường minh ở RetryPolicy, SyncEngine và SyncWorker, có unit test kiểm chứng.
-->

---

# Dispatchers & `Mutex`

<div class="grid grid-cols-12 gap-5 items-start mt-2">
<div class="col-span-5 space-y-3">
  <div class="bp-panel">
    <h2>Dispatcher qua DI</h2>
    <ul class="mt-1.5 space-y-1.5">
      <li><code>Main.immediate</code>: UI</li>
      <li><code>IO</code>: Room, Retrofit</li>
      <li><code>Default</code>: Sort / Diff</li>
    </ul>
  </div>
  <div class="bp-panel">
    <h2>Vì sao <code>Mutex</code>?</h2>
    <p>Tuần tự hóa sync mà <strong>không khóa OS thread</strong> như <code>synchronized</code>.</p>
  </div>
</div>
<div class="col-span-7">

<<< @/snippets/SyncEngine.kt#sync-mutex-push

</div>
</div>

<!--
UI, NetworkMonitor và WorkManager có thể gọi sync cùng lúc. Mutex.withLock chỉ suspend coroutine đang chờ, cho phép gọi hàm suspend bên trong (synchronized không làm được).
-->

---

# Cold Flow vs. Hot Flow

| | Cold `Flow` | `StateFlow` | `SharedFlow` |
| :--- | :--- | :--- | :--- |
| **Chạy khi** | Có collector | Luôn giữ giá trị | Phát sự kiện |
| **Initial value** | Không | **Bắt buộc** | Không |
| **Conflation** | Không | Có (`equals`) | Không |
| **Dùng cho** | Room DAO | `UiState` | One-off event |

<div class="bp-callout mt-6">
  <strong><code>WhileSubscribed(5_000)</code>:</strong> nền &gt;5s tự dừng (tiết kiệm pin) &bull; xoay máy &lt;5s giữ cache.
</div>

<!--
5_000ms là khuyến nghị chính thức của Google: xoay màn hình mất vài trăm ms nên không query lại DB; ẩn app >5s thì ngắt upstream tiết kiệm pin.
-->

---

# Reactive Pipeline (`TaskListViewModel`)

<div class="grid grid-cols-12 gap-4 items-start mt-2">
<div class="col-span-4 space-y-2.5">
  <div class="bp-panel">
    <h2>Toán tử chính</h2>
    <ul class="mt-1.5 space-y-1.5">
      <li><code>debounce(300L)</code></li>
      <li><code>distinctUntilChanged()</code></li>
      <li><code>flatMapLatest</code></li>
      <li><code>combine</code> 6 luồng</li>
    </ul>
  </div>
</div>
<div class="col-span-8">

<<< @/snippets/TaskListViewModel.kt#viewmodel-flow-pipeline

</div>
</div>

<!--
debounce chờ ngừng gõ 300ms mới query Room (tránh query thừa). flatMapLatest tự hủy truy vấn cũ khi user gõ tiếp.
-->

---

# Exponential Backoff & `callbackFlow`

<div class="grid grid-cols-2 gap-4 items-start mt-2">
<div>
  <h2>1. Retry có chọn lọc</h2>

<<< @/snippets/RetryPolicy.kt#exponential-backoff

</div>
<div>
  <h2>2. NetworkCallback &rarr; Flow</h2>

<<< @/snippets/NetworkMonitor.kt#callback-flow-network

</div>
</div>

<!--
Ghi chú: retryWithExponentialBackoff dùng trực tiếp trong SyncEngine; Flow.retryWithBackoff (retryWhen) là helper mẫu cho stream.
Luôn có awaitClose trong callbackFlow để unregister NetworkCallback, tránh memory leak.
Trong Compose luôn dùng collectAsStateWithLifecycle().
-->

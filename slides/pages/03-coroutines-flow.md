---
layout: section
---

# Phần 3: Xử lý Bất đồng bộ nâng cao với Coroutines & Flow
**Phụ trách: Thành viên 3 (Async & Reactive Streams)**

<!--
TV 3 trình bày Phần 3: Cách điều phối nhiều luồng bất đồng bộ an toàn (Structured Concurrency), chống race condition khi sync, xây dựng reactive pipeline trong ViewModel và giám sát mạng bằng callbackFlow.
-->

---

# Structured Concurrency & Phân cấp CoroutineScope

<div class="grid grid-cols-12 gap-4 items-center">
<div class="col-span-6">

```mermaid
flowchart TB
    APP["ApplicationScope<br/>SupervisorJob() + Default"] -->|"Sống suốt vòng đời App"| SYNC["Sync / Write lên Server<br/>(Không bị hủy khi đóng màn hình)"]
    VM["viewModelScope<br/>SupervisorJob() + Main.immediate"] -->|"Gắn với ViewModel"| UIFLOW["Flow UI / Search / Filter<br/>(Tự hủy khi rời màn hình)"]
    LIFE["lifecycleScope + repeatOnLifecycle(STARTED)"] -->|"Gắn với UI Visibility"| COLLECT["Thu thập StateFlow an toàn"]
```

</div>
<div class="col-span-6 space-y-2.5">
  <div class="bp-panel">
    <h2>Tại sao KHÔNG dùng <code>viewModelScope</code> cho thao tác ghi?</h2>
    <p class="mt-1">Nếu user nhấn "Lưu" rồi bấm Back thoát màn hình ngay, <code>viewModelScope</code> bị hủy &rarr; request ghi/sync bị cắt ngang giữa chừng.</p>
  </div>
  <div class="bp-panel" style="border-color: var(--bp-teal);">
    <h2>Giải pháp: Inject <code>@ApplicationScope</code></h2>
    <p class="mt-1">Dùng <code>CoroutineScope(SupervisorJob() + dispatcher)</code> để tác vụ ghi & sync hoàn tất an toàn, đồng thời <strong>dễ thay bằng <code>TestScope</code></strong> khi Unit Test (tránh <code>GlobalScope</code>).</p>
  </div>
</div>
</div>

<!--
Câu hỏi kinh điển của giảng viên: Tại sao không dùng GlobalScope? Vì GlobalScope không thể kiểm soát vòng đời, khó hủy, và làm unit test bị rò rỉ/treo (leaked coroutines).
-->

---

# Xử lý Ngoại lệ & Quy tắc vàng `CancellationException`

<div class="grid grid-cols-2 gap-4">
<div class="bp-panel">
  <h2><code>Job()</code> vs <code>SupervisorJob()</code></h2>
  <ul class="mt-1.5 space-y-1.5">
    <li><strong><code>Job()</code> thường:</strong> Một coroutine con crash &rarr; hủy ngược lên cha &rarr; giết toàn bộ các coroutine anh em khác.</li>
    <li><strong><code>SupervisorJob()</code>:</strong> Lỗi ở một nhánh con <strong>chỉ dừng nhánh đó</strong>, không làm sập <code>ApplicationScope</code> hay các tác vụ khác.</li>
    <li><strong><code>CoroutineExceptionHandler</code>:</strong> Chỉ gắn ở root scope cho tác vụ <code>launch</code> (không bắt được ngoại lệ của <code>async</code> cho đến khi gọi <code>await()</code>).</li>
  </ul>
</div>
<div class="bp-warn">
  <h2>Sai lầm chết người: Nuốt <code>CancellationException</code></h2>
  <p class="mt-1.5">Coroutines dùng <code>CancellationException</code> để hủy hợp tác (cooperative cancellation). Nếu viết:</p>
  <pre class="mt-2 p-2 bg-white rounded text-xs"><code>try { api.sync() }
catch (e: Exception) { /* BỎ QUA -> HỎNG! */ }</code></pre>
  <p class="mt-1.5">Coroutine sẽ <strong>tiếp tục chạy ngầm dù đã bị hủy</strong> (rò rỉ pin, RAM, chạy lặp sau khi rời màn hình). Luôn <code>if (e is CancellationException) throw e</code>!</p>
</div>
</div>

<!--
Đây là một trong những lỗi phổ biến nhất khi dùng Kotlin Coroutines. Demo app kiểm tra explicit catch(e: CancellationException) { throw e } ở cả RetryPolicy, SyncEngine và SyncWorker, và có hẳn 1 unit test kiểm chứng!
-->

---

# Dispatchers & Kiểm soát tranh chấp với `Mutex`

<div class="grid grid-cols-12 gap-4 items-start">
<div class="col-span-5 space-y-2">
  <div class="bp-panel">
    <h2>Chọn Dispatcher qua DI</h2>
    <ul class="mt-1 space-y-1">
      <li><code>Main.immediate</code>: Cập nhật UI Compose.</li>
      <li><code>IO</code>: Room SQLite, Retrofit HTTP, File.</li>
      <li><code>Default</code>: Sort/Diff danh sách lớn.</li>
    </ul>
  </div>
  <div class="bp-panel">
    <h2>Tránh trùng lặp với <code>Mutex</code></h2>
    <p class="mt-1">User bấm Sync + <code>NetworkMonitor</code> + <code>WorkManager</code> có thể gọi sync cùng lúc.</p>
    <p class="mt-1"><code>syncMutex.withLock</code> tuần tự hóa không block OS thread như <code>synchronized</code>.</p>
  </div>
</div>
<div class="col-span-7">

<<< @/snippets/SyncEngine.kt#sync-mutex-push

</div>
</div>

<!--
Phân biệt cho người nghe: Tại sao dùng Mutex của kotlinx.coroutines thay cho từ khóa synchronized của Java? Vì synchronized khóa chết cả thread khi gặp hàm suspend (và thậm chí không biên dịch được nếu gọi suspend bên trong), còn Mutex chỉ suspend coroutine đang chờ.
-->

---

# Cold Flow vs. Hot Flow & `SharingStarted.WhileSubscribed(5_000)`

| Đặc điểm | Cold `Flow` (Room DAO / `flow {}`) | `StateFlow` (Hot) | `SharedFlow` (Hot) |
| :--- | :--- | :--- | :--- |
| **Kích hoạt** | Chỉ chạy khi có collector | Luôn giữ giá trị mới nhất | Phát sự kiện cho các subscriber |
| **Giá trị khởi tạo** | Không bắt buộc | **Bắt buộc** (`initialValue`) | Không cần (`replay = 0..N`) |
| **Khử trùng (Conflation)** | Không mặc định | Tự bỏ qua giá trị giống nhau (`equals`) | Không tự khử trùng |
| **Ứng dụng chuẩn** | Truy vấn SQLite từ Room | Giữ `UiState` cho màn hình | Sự kiện một lần (hoặc `Channel`) |

<div class="bp-callout mt-3">
  <strong>Vì sao dùng <code>WhileSubscribed(5_000)</code> thay cho <code>Eagerly</code> hay <code>Lazily</code>?</strong>
  <ul class="mt-1 space-y-1">
    <li>Khi app xuống nền (&gt; 5 giây), luồng upstream từ Room/NetworkMonitor <strong>tự động dừng</strong> để tiết kiệm pin &amp; tài nguyên.</li>
    <li>Khi người dùng <strong>xoay màn hình</strong> (~vài trăm ms &lt; 5s), ViewModel giữ nguyên cache <code>StateFlow</code> &rarr; <strong>không phải query lại DB</strong>!</li>
  </ul>
</div>

<!--
Con số 5_000ms là khuyến nghị chính thức từ Google Android Architecture Guide để cân bằng giữa tiết kiệm tài nguyên khi background và không reload khi configuration change.
-->

---

# Reactive Pipeline trong `TaskListViewModel`

<div class="grid grid-cols-12 gap-4 items-start">
<div class="col-span-4 space-y-2">
  <div class="bp-panel">
    <h2>Toán tử Flow thực chiến</h2>
    <ul class="mt-1 space-y-1.5">
      <li><code>debounce(300L)</code>: Đợi ngừng gõ 300ms mới query DB.</li>
      <li><code>distinctUntilChanged()</code>: Bỏ qua nếu từ khóa không đổi.</li>
      <li><code>flatMapLatest</code>: Hủy query DB cũ nếu có từ khóa mới.</li>
      <li><code>combine(...)</code>: Hợp nhất 6 luồng thành 1 <code>UiState</code> duy nhất.</li>
    </ul>
  </div>
</div>
<div class="col-span-8">

<<< @/snippets/TaskListViewModel.kt#viewmodel-flow-pipeline

</div>
</div>

<!--
Code thực tế từ TaskListViewModel.kt. Giải thích cách flatMapLatest tự động cancel Flow query Room trước đó khi người dùng gõ tiếp ký tự mới.
-->

---

# Exponential Backoff với `retryWhen` & Giám sát mạng `callbackFlow`

<div class="grid grid-cols-2 gap-4 items-start">
<div>
  <h2>1. Retry có chọn lọc (Exponential Backoff)</h2>
  <p class="text-xs text-slate-600 mb-1.5">Chỉ retry lỗi mạng/5xx; không retry 4xx hay <code>CancellationException</code>. <code>retryWithExponentialBackoff</code> dùng trong <code>SyncEngine</code>; <code>Flow.retryWithBackoff</code> là helper mẫu cho stream.</p>

<<< @/snippets/RetryPolicy.kt#exponential-backoff

</div>
<div>
  <h2>2. Bọc NetworkCallback thành <code>Flow&lt;Boolean&gt;</code></h2>
  <p class="text-xs text-slate-600 mb-1.5"><code>callbackFlow</code> + <code>awaitClose</code> tự hủy đăng ký listener khi không còn collector.</p>

<<< @/snippets/NetworkMonitor.kt#callback-flow-network

</div>
</div>

<!--
Nhấn mạnh 2 chi tiết quan trọng: (1) Nếu quên awaitClose trong callbackFlow sẽ bị rò rỉ memory/ConnectivityManager callback; (2) Trong Compose UI luôn dùng collectAsStateWithLifecycle() (tương đương repeatOnLifecycle(STARTED)) để không collect khi app ở nền.
-->

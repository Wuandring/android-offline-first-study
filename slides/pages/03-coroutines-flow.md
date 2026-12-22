---
layout: section
---

<div class="chapter">03</div>

# Xử lý nhiều việc cùng lúc

<div class="question">Bạn vẫn có thể gõ tìm kiếm trong lúc ứng dụng đang gửi dữ liệu</div><div class="byline">Nguyễn Lê Minh Quân · 24120219</div>

<!--
Quân trình bày Phần 3: Structured Concurrency, xử lý ngoại lệ, Mutex, Flow operators và callbackFlow.
-->

---

<div class="folio"><b>Android Offline-First</b><span>Coroutines và Flow</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Rời màn hình rồi, việc nào nên tiếp tục?

<div class="columns"><div class="unit"><div class="eyebrow">01</div><h2>Tìm kiếm</h2><p>Khi ViewModel bị hủy, các tác vụ trong viewModelScope cũng dừng</p></div><div class="unit"><div class="eyebrow">02</div><h2>Đồng bộ</h2><p>Tác vụ trong ApplicationScope có thể tiếp tục khi bạn rời màn hình, miễn là tiến trình còn chạy</p></div></div>

<div class="insight">Scope xác định khi nào một nhóm coroutine bắt đầu và khi nào chúng phải dừng</div>

<!--
Vì sao không dùng viewModelScope cho ghi/sync? User nhấn Lưu rồi Back là request bị cắt ngang.
Vì sao không dùng GlobalScope? Không kiểm soát vòng đời và làm treo/rò rỉ unit test.
-->

---

<div class="folio"><b>Android Offline-First</b><span>Coroutines và Flow</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Một tác vụ lỗi có làm các tác vụ khác dừng?

| Cơ chế|Khi một coroutine con gặp lỗi chưa xử lý |
| :---|:--- |
| Job|Lỗi có thể lan lên cha và hủy các tác vụ con khác |
| SupervisorJob|Các tác vụ con cùng cấp vẫn có thể tiếp tục |
| CancellationException|Báo tác vụ đã bị hủy, cần chuyển tiếp để coroutine dừng đúng lúc |

<div class="insight">Ví dụ, lỗi khi tải danh sách không nhất thiết phải làm dừng việc theo dõi kết nối mạng</div>

<!--
Nuốt CancellationException làm coroutine chạy ngầm mãi dù đã bị hủy (hao pin/RAM). App demo rethrow tường minh ở RetryPolicy, SyncEngine và SyncWorker, có unit test kiểm chứng.
-->

---

<div class="folio"><b>Android Offline-First</b><span>Coroutines và Flow</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Nếu hai nơi cùng yêu cầu đồng bộ?

<div class="sample"><div class="explain"><h2>Một lượt đang chạy</h2><p>Ứng dụng vừa có mạng và bắt đầu gửi các lệnh đang chờ</p><h2>Bạn bấm Đồng bộ</h2><p>Mutex cho lượt thứ hai chờ đến khi lượt đầu kết thúc</p></div>
<div class="source">
<div class="eyebrow">SyncEngine.kt<span>Kotlin</span></div>

```kotlin {1}
syncMutex.withLock {
    for (op in outboxDao.getAllPendingOrdered()) {
        pushOperation(op)
    }
    pullRemoteAndMerge()
}
```

</div>
</div>

<div class="insight">Coroutine có thể tạm dừng trong lúc chờ Mutex, để luồng xử lý làm việc khác</div>

<!--
UI, NetworkMonitor và WorkManager có thể gọi sync cùng lúc. Mutex.withLock chỉ suspend coroutine đang chờ, cho phép gọi hàm suspend bên trong (synchronized không làm được).
-->

---

<div class="folio"><b>Android Offline-First</b><span>Coroutines và Flow</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Khi nào Flow bắt đầu phát dữ liệu?

<div class="columns"><div class="unit"><div class="eyebrow">01</div><h2>Cold Flow</h2><p>Mỗi lần có người bắt đầu theo dõi, Flow chạy lại phần tạo dữ liệu</p></div><div class="unit"><div class="eyebrow">02</div><h2>StateFlow</h2><p>Nhiều nơi có thể cùng theo dõi một trạng thái và đọc giá trị mới nhất</p></div></div><div class="pathway"><strong>Rời màn hình</strong><span>→</span><strong>Chờ 5 giây</strong><span>→</span><strong>Dừng theo dõi nguồn</strong></div>

<div class="insight">Trong ứng dụng này, WhileSubscribed giữ nguồn thêm 5 giây để tránh khởi động lại khi xoay máy</div>

<!--
5_000ms là khuyến nghị chính thức của Google: xoay màn hình mất vài trăm ms nên không query lại DB; ẩn app >5s thì ngắt upstream tiết kiệm pin.
-->

---

<div class="folio"><b>Android Offline-First</b><span>Coroutines và Flow</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Gõ “Work” có cần tìm bốn lần?

<div class="sample"><div class="explain"><h2>Chờ bạn gõ xong</h2><p>Sau 300 ms không có phím mới, ứng dụng lấy từ khóa cuối cùng</p><h2>Chỉ theo dõi kết quả mới</h2><p>Bỏ qua từ khóa trùng và dừng theo dõi truy vấn cũ khi có từ khóa mới</p></div>
<div class="source">
<div class="eyebrow">TaskListViewModel.kt<span>Kotlin</span></div>

```kotlin {1|3}
.debounce(300L)
.distinctUntilChanged()
.flatMapLatest { query ->
    observeTasksUseCase(query)
}
```

</div>
</div>

<div class="insight">Gõ nhanh <s>W</s> <s>Wo</s> <s>Wor</s> <mark>Work</mark> thì Room chỉ tìm từ khóa cuối cùng</div>

<!--
debounce chờ ngừng gõ 300ms mới query Room (tránh query thừa). flatMapLatest tự hủy truy vấn cũ khi user gõ tiếp.
-->

---

<div class="folio"><b>Android Offline-First</b><span>Coroutines và Flow</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Mất kết nối giữa lúc gửi thì sao?

<div class="columns"><div class="unit"><div class="eyebrow">01</div><h2>Thử lại có khoảng nghỉ</h2><p>Khi gặp lỗi tạm thời, ứng dụng tăng dần thời gian chờ giữa các lần gửi</p></div><div class="unit"><div class="eyebrow">02</div><h2>Theo dõi kết nối</h2><p>callbackFlow chuyển thông báo mạng của Android thành dữ liệu mà ứng dụng có thể theo dõi</p></div></div>

<div class="insight">Khi dừng theo dõi, awaitClose gỡ đăng ký nhận thông báo mạng</div>

<!--
Ghi chú: retryWithExponentialBackoff dùng trực tiếp trong SyncEngine; Flow.retryWithBackoff (retryWhen) là helper mẫu cho stream.
Luôn có awaitClose trong callbackFlow để unregister NetworkCallback, tránh memory leak.
Trong Compose luôn dùng collectAsStateWithLifecycle().
-->

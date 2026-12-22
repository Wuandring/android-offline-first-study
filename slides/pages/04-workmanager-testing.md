---
layout: section
---

<div class="chapter">04</div>

# Phần 4 · Đồng bộ nền và kiểm thử bất đồng bộ

<div class="question">Bạn thêm việc trong lúc mất mạng rồi về màn hình chính</div><div class="byline">Bùi Phương Nam · 24120502</div>

<!--
Nếu người dùng vừa lưu một tác vụ khi mất mạng rồi thoát ứng dụng, ai sẽ gửi tác vụ đó lên server? Theo dõi một lệnh CREATE từ lúc ghi Room đến khi nhận được phản hồi.
-->

---

<div class="folio"><b>Android Offline-First</b><span>WorkManager</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Sau khi ứng dụng bị tắt, điều gì còn lại?

<div class="columns"><div class="unit"><div class="eyebrow">01</div><h2>Room giữ dữ liệu</h2><p>Công việc và lệnh CREATE vẫn nằm trong bộ nhớ lưu trữ của máy</p></div><div class="unit"><div class="eyebrow">02</div><h2>WorkManager giữ lịch</h2><p>Khi đủ điều kiện, Android có thể chạy lại tác vụ để đọc Outbox</p></div></div><div class="pathway"><strong>Có mạng</strong><span>→</span><strong>Worker đọc Outbox</strong><span>→</span><strong>Gửi công việc</strong></div>

<div class="insight">Android quyết định thời điểm chạy nên công việc có thể chưa được gửi ngay khi có mạng</div>

<!--
Room và WorkManager có hai cơ sở dữ liệu riêng. Nếu tiến trình dừng giữa lúc ghi Room và lúc lưu yêu cầu chạy ngay, lần đồng bộ định kỳ đã lên lịch có thể đọc lại Outbox. Doze có thể trì hoãn công việc. Demo dùng dừng tiến trình nền, tránh Force stop.
-->

---

<div class="folio"><b>Android Offline-First</b><span>WorkManager</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Khi nào SyncWorker yêu cầu thử lại?

<div class="sample"><div class="explain"><h2>Có thể thử lại</h2><p>Mất kết nối hoặc server trả lỗi 500 → giữ lệnh trong Outbox</p><h2>Dừng lượt này</h2><p>Lỗi không thể tự khắc phục như 404 → Worker báo thất bại</p></div>
<div class="source">
<div class="eyebrow">SyncWorker.kt<span>Kotlin</span></div>

```kotlin {2-3}
is SyncResult.RetryableFailure -> {
    if (runAttemptCount < MAX_RETRY_ATTEMPTS)
        Result.retry()
    else Result.failure()
}
```

</div>
</div>

<div class="insight">Mỗi yêu cầu có một lần chạy đầu và tối đa 5 lần thử lại</div>

<!--
OfflineFirstApp triển khai Configuration.Provider và truyền HiltWorkerFactory vào setWorkerFactory. Manifest dùng tools:node="remove" cho riêng androidx.work.WorkManagerInitializer để AndroidX Startup không khởi tạo WorkManager với cấu hình mặc định. Hilt cung cấp SyncEngine, WorkManager cung cấp Context và WorkerParameters. Khi worker bị hủy, CancellationException truyền ra ngoài doWork().
-->

---

<div class="folio"><b>Android Offline-First</b><span>WorkManager</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Hai lịch đồng bộ cùng chờ kết nối mạng

| Khi nào?|WorkManager làm gì? |
| :---|:--- |
| Vừa lưu công việc|Xếp một lượt gửi khi có mạng |
| Có thêm việc trong lúc gửi|Nối lượt mới vào sau lượt đang chạy |
| Đến kỳ kiểm tra|Đọc lại Outbox để tìm lệnh còn sót |
| Mở lại ứng dụng|Giữ lịch định kỳ đã có, tránh tạo lịch trùng |

<div class="insight">Chu kỳ đặt là 15 phút • Android có thể chạy muộn hơn để tiết kiệm pin</div>

<!--
Nếu chỉ dùng KEEP cho công việc một lần, một lệnh phát sinh sau khi worker đọc Outbox có thể phải đợi lịch định kỳ. REPLACE có thể hủy yêu cầu đang gửi. APPEND_OR_REPLACE cho phép thêm một lượt đọc tiếp theo. Thời gian backoff là mức chờ dự kiến của cùng một yêu cầu.
-->

---

<div class="folio"><b>Android Offline-First</b><span>WorkManager</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Một lệnh CREATE có thể được gửi hai lần

<div class="pathway"><strong>Gửi mã A</strong><span>→</span><strong>Server đã lưu</strong><span>→</span><strong>Mất phản hồi</strong></div><div class="columns"><div class="unit"><div class="eyebrow">01</div><h2>Điện thoại gửi lại</h2><p>Vì chưa nhận xác nhận, ứng dụng gửi lại lệnh tạo với đúng mã A</p></div><div class="unit"><div class="eyebrow">02</div><h2>Server nhận ra mã A</h2><p>Server trả về công việc đã lưu thay vì tạo thêm một bản nữa</p></div></div>

<div class="insight">Hai lần gửi cùng UUID → danh sách vẫn chỉ có một công việc</div>

<!--
Ví dụ mất phản hồi được kiểm tra bằng cách để API giả tạo task trước rồi ném CancellationException. Lượt sau gửi lại cùng UUID. Mock server trả 201 cho lần đầu và 200 khi gửi lại. Quy tắc này áp dụng cho POST, còn PUT dùng baseVersion và có thể nhận 409.
-->

---

<div class="folio"><b>Android Offline-First</b><span>WorkManager</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Kiểm chứng mốc 300 ms bằng thời gian ảo

<div class="sample"><div class="explain"><h2>Gõ W rồi gõ Work</h2><p>Bộ đếm bắt đầu lại từ lần nhập cuối cùng</p><h2>Cho đồng hồ ảo chạy</h2><p>Đến mốc 300 ms, runCurrent chạy tác vụ đang chờ tại đúng mốc đó</p></div>
<div class="source">
<div class="eyebrow">TaskListViewModelTest.kt<span>Kotlin</span></div>

```kotlin {1|4-5}
advanceTimeBy(300)
expectNoEvents()
assertEquals(listOf(""), repo.queries)
runCurrent()
assertEquals(listOf("", "Work"), repo.queries)
```

</div>
</div>

<div class="insight">Ngoài lần tải ban đầu, ứng dụng chỉ tìm “Work” và bỏ qua “W”</div>

<!--
Thời gian ảo bắt đầu tính lại từ phím cuối cùng. Nếu debounce bị bỏ hoặc giảm xuống dưới 300 ms, danh sách truy vấn sẽ thay đổi quá sớm. Nếu tăng quá 300 ms thì sau runCurrent vẫn chưa có Work. Kiểm tra riêng việc dừng tiến trình thật và khôi phục mạng trên emulator ở demo số 3.
-->

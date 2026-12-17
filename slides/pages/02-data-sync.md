---
layout: section
---

# Phần 2: Lưu trữ Cục bộ, Đồng bộ & Giải quyết Xung đột
**Phụ trách: Thành viên 2 (Data & Sync Layer)**

<!--
TV 2 trình bày Phần 2: Đi sâu vào tầng Data — thiết kế bảng Room chứa metadata đồng bộ, Outbox Pattern, Optimistic UI và xử lý Conflict HTTP 409.
-->

---

# Thiết kế Room Entity phục vụ Đồng bộ & Conflict

<div class="grid grid-cols-12 gap-4 items-start">
<div class="col-span-5 space-y-2">
  <div class="bp-panel">
    <h2>Metadata bắt buộc phải có</h2>
    <ul class="mt-1 space-y-1">
      <li><code>id</code>: <strong>Client UUID</strong> để tạo bản ghi offline không trùng khóa.</li>
      <li><code>version</code>: Số phiên bản dùng cho <em>Optimistic Locking</em>.</li>
      <li><code>isDeleted</code>: Cờ <strong>Tombstone</strong> (xóa mềm) trước khi server xác nhận.</li>
      <li><code>syncStatus</code>: <code>SYNCED</code>, <code>PENDING_*</code>, <code>CONFLICT</code>.</li>
      <li><code>conflictServer*</code>: Ảnh chụp dữ liệu server khi xảy ra HTTP 409.</li>
    </ul>
  </div>
</div>
<div class="col-span-7">

<<< @/snippets/TaskEntity.kt#task-entity

</div>
</div>

<!--
Giải thích tại sao không dùng AutoIncrement Int của SQLite làm Primary Key: nếu 2 thiết bị tạo mới offline cùng ID=1 sẽ đụng nhau trên server; dùng UUID sinh từ client giúp thao tác CREATE idempotent.
-->

---

# Chiến lược Đọc & Ghi dữ liệu Offline-First

<div class="grid grid-cols-2 gap-4">
<div class="bp-panel">
  <h2>Chiến lược Đọc (Read)</h2>
  <ul class="mt-1.5 space-y-1.5">
    <li><strong>Cache-then-Network:</strong> Đọc Room ngay lập tức, sau đó mới gọi API.</li>
    <li><strong>Stale-While-Revalidate:</strong> Hiển thị dữ liệu cục bộ (có thể hơi cũ) trong khi nền đang fetch bản mới để merge.</li>
    <li><strong>NetworkBoundResource:</strong> Luồng reactive chuẩn (Read DB &rarr; ShouldFetch? &rarr; Fetch API &rarr; Save DB &rarr; Emit DB).</li>
  </ul>
</div>
<div class="bp-panel">
  <h2>Chiến lược Ghi (Write + Optimistic UI)</h2>
  <ul class="mt-1.5 space-y-1.5">
    <li><strong>Optimistic UI:</strong> Ghi thẳng vào Room DB trước &rarr; UI cập nhật tức thì (&lt;16ms), gắn badge <span class="bp-badge bp-badge-pending">Chờ đồng bộ</span>.</li>
    <li><strong>Atomic @Transaction:</strong> Ghi bảng <code>tasks</code> và bảng <code>outbox_operations</code> trong <strong>1 transaction duy nhất</strong> để không bao giờ bị mất lệnh sync khi crash.</li>
    <li><strong>Rollback / Flag:</strong> Nếu server từ chối, đánh dấu lỗi hoặc <code>CONFLICT</code> để người dùng quyết định.</li>
  </ul>
</div>
</div>

<!--
Nhấn mạnh điểm ăn tiền: nếu lưu Task thành công mà chưa kịp lưu Outbox thì app crash, dữ liệu sẽ kẹt mãi ở máy người dùng. @Transaction trong Room đảm bảo cả hai cùng thành công hoặc cùng rollback.
-->

---

# Outbox Pattern: Hàng đợi Đồng bộ Bền vững

<div class="grid grid-cols-12 gap-4 items-start">
<div class="col-span-5 space-y-2.5">
  <div class="bp-panel">
    <h2>Tại sao cần bảng <code>outbox_operations</code>?</h2>
    <ul class="mt-1 space-y-1">
      <li>Lưu danh sách thao tác <code>CREATE / UPDATE / DELETE</code> theo thứ tự thời gian (FIFO).</li>
      <li>Theo dõi <code>retryCount</code> và <code>lastError</code> cho từng tác vụ.</li>
      <li>Hỗ trợ cờ <code>forceOverwrite</code> khi người dùng chọn ghi đè giải quyết xung đột.</li>
    </ul>
  </div>
  <div class="bp-callout">
    <strong>Coalescing (Gộp thao tác thừa):</strong> Tạo mới khi offline (<code>PENDING_CREATE</code>) rồi xóa ngay khi vẫn offline &rarr; xóa sạch cả Task lẫn Outbox, <strong>không tốn 1 request nào</strong> lên server!
  </div>
</div>
<div class="col-span-7">

<<< @/snippets/OutboxOperationEntity.kt#outbox-entity

</div>
</div>

<!--
Giải thích cấu trúc OutboxOperationEntity và quy tắc coalescing giúp tiết kiệm băng thông và tránh lỗi xóa bản ghi chưa từng tồn tại trên server.
-->

---

# Giao dịch Nguyên tử (`@Transaction`) trong `TaskDao`

<div class="grid grid-cols-12 gap-4 items-start">
<div class="col-span-4 space-y-2">
  <div class="bp-panel">
    <h2>Đảm bảo All-or-Nothing</h2>
    <ul class="mt-1 space-y-1">
      <li><code>upsert(task)</code> và <code>insertOutboxOp</code> chạy trong <strong>cùng 1 SQLite Transaction</strong>.</li>
      <li>Nếu task đang <code>PENDING_CREATE</code> và user sửa tiếp &rarr; giữ nguyên op <code>CREATE</code> để đẩy bản mới nhất.</li>
      <li>Nếu user xóa task đang <code>PENDING_CREATE</code> &rarr; dọn sạch DB cục bộ.</li>
    </ul>
  </div>
</div>
<div class="col-span-8">

<<< @/snippets/TaskDao.kt#dao-transaction

</div>
</div>

<!--
Đọc qua hàm saveLocalMutationAndEnqueue: đây là trái tim đảm bảo tính toàn vẹn dữ liệu giữa UI state trong bảng tasks và hàng đợi đồng bộ trong outbox_operations.
-->

---

# Pha 1: Optimistic Write &amp; Push Outbox (FIFO + Mutex)

```mermaid
%%{init: {'flowchart': {'nodeSpacing': 18, 'rankSpacing': 36, 'padding': 8}}}%%
flowchart LR
    U["1. Create/Edit"] -->|"@Transaction"| DB1[("Room: Task + Outbox")]
    DB1 -->|"Flow tức thì"| UI1["UI: PENDING"]
    DB1 -->|"Push FIFO"| API1["2. API POST/PUT/DELETE"]
    API1 -->|"200 / 201"| OK["3a. SYNCED + Xóa Outbox"]
    API1 -->|"409 Conflict"| CF["3b. CONFLICT + serverTask"]
```

<div class="bp-callout mt-4">
  <strong>Đảm bảo toàn vẹn:</strong> Toàn bộ hàng đợi Outbox được đẩy tuần tự trong <code>syncMutex.withLock</code>. Nếu gặp lỗi nghiệp vụ <code>409 Conflict</code>, lệnh bị xóa khỏi Outbox và gắn cờ <code>CONFLICT</code> để tránh vòng lặp retry vô tận.
</div>

<!--
Giải thích Pha 1: Mọi thao tác ghi đều đi vào Room + Outbox trước, rồi SyncEngine đẩy lần lượt từng lệnh theo thứ tự FIFO.
-->

---

# Pha 2: Safe Pull Merge (Bảo vệ dữ liệu Local)

```mermaid
%%{init: {'flowchart': {'nodeSpacing': 18, 'rankSpacing': 36, 'padding': 8}}}%%
flowchart LR
    API2["4. GET /api/tasks"] --> CHK{"5. Local == SYNCED?"}
    CHK -->|"Có"| MERGE["6a. Cập nhật từ Server"]
    CHK -->|"PENDING / CONFLICT"| KEEP["6b. Giữ nguyên Local"]
    MERGE --> DB2[("7. Room SSOT -> UI Update")]
```

<div class="bp-callout mt-4">
  <strong>Quy tắc vàng Safe Pull Merge:</strong> Khi tải dữ liệu từ Server về, <code>SyncEngine</code> chỉ ghi đè các bản ghi cục bộ đang ở trạng thái <code>SYNCED</code>. Mọi chỉnh sửa đang <code>PENDING_*</code> hoặc <code>CONFLICT</code> được bảo vệ tuyệt đối.
</div>

<!--
Nhấn mạnh quy tắc Safe Pull Merge ở cuối: Khi Pull dữ liệu từ Server về, TUYỆT ĐỐI KHÔNG ghi đè các dòng đang có trạng thái PENDING_* hoặc CONFLICT trên máy, nếu không sẽ mất công sức người dùng vừa sửa offline!
-->

---

# Chiến lược Giải quyết Xung đột (Conflict Resolution)

| Chiến lược | Cơ chế hoạt động | Ưu điểm | Nhược điểm / Khi nào dùng |
| :--- | :--- | :--- | :--- |
| **Last-Write-Wins (LWW)** | Dựa theo `updatedAt` mới nhất | Rất đơn giản | Dễ mất dữ liệu nếu đồng hồ thiết bị lệch |
| **Server-Wins / Client-Wins** | Một phía luôn ghi đè phía kia | Không cần hỏi user | Có thể ghi đè nhầm sửa đổi quan trọng |
| **Optimistic Locking** | Gửi kèm `baseVersion`, server check `409` | **Phát hiện xung đột chính xác 100%** | Cần UI cho phép user đối chiếu |
| **Field-level Merge / CRDT** | Gộp từng trường hoặc cấu trúc toán học | Trải nghiệm tốt nhất (Google Docs) | Độ phức tạp triển khai cao |

<div class="bp-callout mt-4">
  <strong>Lựa chọn của Nhóm 4:</strong> Dùng <strong>Optimistic Locking (HTTP 409)</strong> để phát hiện chính xác xung đột và lưu snapshot Server trong Room, cho phép người dùng chọn Giữ Local, Lấy Server, hoặc Gộp cả hai.
</div>

<!--
So sánh rõ 4 chiến lược để giảng viên thấy nhóm hiểu bản chất đánh đổi chứ không chọn bừa Last-Write-Wins.
-->

---

# Cài đặt Phát hiện HTTP 409 trong `SyncEngine`

<div class="grid grid-cols-12 gap-4 items-start">
<div class="col-span-4 space-y-2">
  <div class="bp-panel">
    <h2>Xử lý khi nhận <code>409 Conflict</code></h2>
    <ul class="mt-1 space-y-1.5">
      <li>Parse <code>ConflictErrorDto</code> chứa bản mới nhất trên Server (<code>serverTask</code>).</li>
      <li>Lưu snapshot vào Room và chuyển <code>syncStatus = CONFLICT</code>.</li>
      <li><strong>Xóa Outbox Op</strong> để chặn WorkManager retry vô tận.</li>
    </ul>
  </div>
</div>
<div class="col-span-8">

<<< @/snippets/SyncEngine.kt#sync-conflict-handling

</div>
</div>

<!--
handleVersionConflict lưu ảnh chụp serverTask vào Room và xóa Outbox Op để chặn retry vô tận.
-->

---

# Cài đặt Hợp nhất Xung đột trong `Repository`

<div class="grid grid-cols-12 gap-4 items-start">
<div class="col-span-4 space-y-2">
  <div class="bp-panel">
    <h2>3 Chiến lược cho người dùng</h2>
    <ul class="mt-1 space-y-1.5">
      <li><code>KEEP_SERVER</code>: Áp dụng bản Server, đánh dấu <code>SYNCED</code> ngay.</li>
      <li><code>KEEP_LOCAL</code>: Cập nhật <code>version = serverVersion</code> và đẩy lại với <code>forceOverwrite = true</code>.</li>
      <li><code>MERGE_BOTH</code>: Gộp cả nội dung Local + Server rồi đẩy lại lên Server.</li>
    </ul>
  </div>
</div>
<div class="col-span-8">

<<< @/snippets/OfflineFirstTaskRepository.kt#conflict-resolve

</div>
</div>

<!--
resolveConflict áp dụng lựa chọn của user và đẩy lại với forceOverwrite = true.
-->

---

# Mở rộng: Phân trang Offline-First với Paging 3 + `RemoteMediator`

<div class="grid grid-cols-12 gap-4 items-center mt-2">
<div class="col-span-6">

```mermaid
flowchart TB
    UI["LazyColumn<br/>(LazyPagingItems)"] <--> PAGER["Pager + PagingSource<br/>(Room DB)"]
    PAGER <-->|"LoadType: REFRESH / APPEND"| MED["RemoteMediator"]
    MED -->|"Fetch page + RemoteKeys"| API["REST API"]
    API -->|"Response"| MED
    MED -->|"@Transaction Save Items + Keys"| ROOM[("Room DB")]
    ROOM -->|"Invalidate PagingSource"| PAGER
```

</div>
<div class="col-span-6 space-y-2.5">
  <div class="bp-panel">
    <h2>Khi nào dùng Room Flow vs Paging 3?</h2>
    <ul class="mt-1 space-y-1.5">
      <li><strong>Room <code>Flow&lt;List&lt;T&gt;&gt;</code>:</strong> Tốt nhất cho tập dữ liệu vừa (&lt; vài nghìn dòng), filter/sort động mượt mà (như App Demo).</li>
      <li><strong>Paging 3 + <code>RemoteMediator</code>:</strong> Bắt buộc khi danh sách rất lớn (News Feed, E-commerce) cần tải từng trang nhưng vẫn xem offline được.</li>
    </ul>
  </div>
  <div class="bp-callout">
    <strong>Lưu ý nâng cao:</strong> Cần thêm bảng <code>RemoteKeys</code> trong Room để lưu con trỏ <code>prevKey / nextKey</code> của từng trang trong cùng <code>@Transaction</code>.
  </div>
</div>
</div>

<!--
Phần mở rộng ăn điểm khi thuyết trình: Giải thích đúng kiến trúc Paging 3 RemoteMediator vẫn tuân thủ SSOT (RemoteMediator không trả data cho UI mà ghi vào Room để PagingSource của Room tự invalidate và phát lên UI).
-->

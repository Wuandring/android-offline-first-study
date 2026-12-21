---
layout: section
---

# Phần 2: Room, Outbox & Conflict
**Nguyễn Lê Minh Quân (24120219)**

<!--
Quân trình bày Phần 2: thiết kế bảng Room phục vụ đồng bộ, Outbox Pattern trong @Transaction, Safe Pull Merge và xử lý HTTP 409 Conflict.
-->

---

# Room Entity phục vụ Đồng bộ

<div class="grid grid-cols-12 gap-5 items-start mt-2">
<div class="col-span-5 space-y-2.5">
  <div class="bp-panel">
    <h2>Metadata bắt buộc</h2>
    <ul class="mt-1.5 space-y-1.5">
      <li><code>id</code>: <strong>Client UUID</strong> (idempotent)</li>
      <li><code>version</code>: Optimistic Locking</li>
      <li><code>isDeleted</code>: Xóa mềm (Tombstone)</li>
      <li><code>syncStatus</code>: <code>SYNCED / PENDING / CONFLICT</code></li>
      <li><code>conflictServer*</code>: Snapshot 409</li>
    </ul>
  </div>
</div>
<div class="col-span-7">

<<< @/snippets/TaskEntity.kt#task-entity

</div>
</div>

<!--
Giải thích vì sao không dùng AutoIncrement Int làm Primary Key: 2 máy tạo offline sẽ trùng ID=1 trên server; Client UUID giúp POST idempotent khi retry.
-->

---

# Đọc & Ghi Offline-First

<div class="grid grid-cols-2 gap-6 mt-4">
<div class="bp-panel">
  <h2>Đọc (Read)</h2>
  <ul class="mt-2 space-y-2">
    <li><strong>Cache-then-Network</strong></li>
    <li><strong>Stale-While-Revalidate</strong></li>
    <li><strong>Room Flow</strong> phát tức thì</li>
  </ul>
</div>
<div class="bp-panel" style="border-color: var(--bp-teal);">
  <h2>Ghi (Write)</h2>
  <ul class="mt-2 space-y-2">
    <li><strong>Optimistic UI</strong> (&lt;16ms)</li>
    <li><strong>Atomic <code>@Transaction</code></strong> (Task + Outbox)</li>
    <li>Gắn nhãn <span class="bp-badge bp-badge-pending">Chờ đồng bộ</span></li>
  </ul>
</div>
</div>

<!--
Nếu ghi Task xong mà app crash trước khi kịp ghi Outbox, dữ liệu sẽ kẹt mãi trên máy. @Transaction đảm bảo cả hai cùng thành công hoặc cùng rollback.
-->

---

# Outbox Pattern & Coalescing

<div class="grid grid-cols-12 gap-5 items-start mt-2">
<div class="col-span-5 space-y-3">
  <div class="bp-panel">
    <h2>Hàng đợi <code>outbox_operations</code></h2>
    <ul class="mt-1.5 space-y-1.5">
      <li>Lưu <code>CREATE / UPDATE / DELETE</code> (FIFO)</li>
      <li>Theo dõi <code>retryCount</code>, <code>lastError</code></li>
      <li>Cờ <code>forceOverwrite</code> khi giải quyết 409</li>
    </ul>
  </div>
  <div class="bp-callout">
    <strong>Coalescing:</strong> Tạo rồi xóa offline &rarr; dọn sạch cả 2 bảng, <strong>0 API call</strong>.
  </div>
</div>
<div class="col-span-7">

<<< @/snippets/OutboxOperationEntity.kt#outbox-entity

</div>
</div>

<!--
Giải thích cấu trúc OutboxOperationEntity và quy tắc coalescing giúp tiết kiệm băng thông, tránh lỗi DELETE bản ghi chưa từng tồn tại trên server.
-->

---

# Atomic `@Transaction` trong `TaskDao`

<div class="grid grid-cols-12 gap-4 items-start mt-2">
<div class="col-span-4 space-y-2.5">
  <div class="bp-panel">
    <h2>All-or-Nothing</h2>
    <ul class="mt-1.5 space-y-1.5">
      <li>Ghi <code>tasks</code> + <code>outbox</code> cùng transaction</li>
      <li><code>PENDING_CREATE</code> + sửa &rarr; giữ <code>CREATE</code></li>
      <li><code>PENDING_CREATE</code> + xóa &rarr; xóa sạch local</li>
    </ul>
  </div>
</div>
<div class="col-span-8">

<<< @/snippets/TaskDao.kt#dao-transaction

</div>
</div>

<!--
saveLocalMutationAndEnqueue là trái tim đảm bảo tính toàn vẹn giữa bảng tasks và outbox_operations.
-->

---

# Pha 1: Optimistic Write & Push Outbox

```mermaid
flowchart LR
    U["Create / Edit"] -->|"@Transaction"| DB1[("Task + Outbox")]
    DB1 -->|"Flow"| UI1["UI: PENDING"]
    DB1 -->|"FIFO + Mutex"| API1["POST / PUT / DELETE"]
    API1 -->|"200 / 201"| OK["SYNCED + Xóa Outbox"]
    API1 -->|"409"| CF["CONFLICT + Snapshot"]
```

<div class="bp-callout mt-6 text-center">
  Gặp <strong>409 Conflict</strong> &rarr; gỡ lệnh khỏi Outbox, tránh retry vô tận.
</div>

<!--
Mọi thao tác ghi đều commit Room + Outbox trước, rồi SyncEngine đẩy tuần tự từng lệnh FIFO trong syncMutex.withLock.
-->

---

# Pha 2: Safe Pull Merge

```mermaid
flowchart LR
    API2["GET /api/tasks"] --> CHK{"Local == SYNCED?"}
    CHK -->|"Có"| MERGE["Cập nhật từ Server"]
    CHK -->|"PENDING / CONFLICT"| KEEP["Giữ nguyên Local"]
    MERGE --> DB2[("Room SSOT -> UI")]
```

<div class="bp-callout mt-6 text-center">
  Chỉ ghi đè dòng <code>SYNCED</code> &mdash; bảo vệ tuyệt đối thay đổi chưa đồng bộ.
</div>

<!--
Khi Pull về tuyệt đối không ghi đè dòng PENDING_* hoặc CONFLICT; ngoài ra bước pushOperation cũng đối chiếu snapshot để không mất chỉnh sửa phát sinh lúc request đang bay.
-->

---

# 4 chiến lược Conflict Resolution

| Chiến lược | Cơ chế | Ưu / Nhược |
| :--- | :--- | :--- |
| **Last-Write-Wins** | So `updatedAt` | Đơn giản, dễ mất data khi lệch giờ |
| **Server / Client-Wins** | Một phía đè | Không hỏi user, dễ đè nhầm |
| **Optimistic Locking** | `baseVersion` + `409` | **Chính xác 100%**, cần UI đối chiếu |
| **CRDT / Field Merge** | Gộp từng trường | Mượt nhất, triển khai phức tạp |

<div class="bp-callout mt-5">
  Nhóm chọn <strong>Optimistic Locking (HTTP 409)</strong> + 3 lựa chọn cho user.
</div>

<!--
So sánh 4 chiến lược để hội đồng thấy nhóm hiểu đánh đổi chứ không chọn bừa Last-Write-Wins.
-->

---

# Bắt HTTP 409 trong `SyncEngine`

<div class="grid grid-cols-12 gap-4 items-start mt-2">
<div class="col-span-4 space-y-2.5">
  <div class="bp-panel">
    <h2>Khi nhận <code>409</code></h2>
    <ul class="mt-1.5 space-y-1.5">
      <li>Parse <code>serverTask</code></li>
      <li>Lưu snapshot, gắn <code>CONFLICT</code></li>
      <li><strong>Xóa Outbox Op</strong></li>
    </ul>
  </div>
</div>
<div class="col-span-8">

<<< @/snippets/SyncEngine.kt#sync-conflict-handling

</div>
</div>

<!--
handleVersionConflict lưu snapshot bản server vào Room và xóa outbox operation để chặn vòng lặp retry 409 vô tận.
-->

---

# Giải quyết Conflict trong `Repository`

<div class="grid grid-cols-12 gap-4 items-start mt-2">
<div class="col-span-4 space-y-2.5">
  <div class="bp-panel">
    <h2>3 lựa chọn</h2>
    <ul class="mt-1.5 space-y-1.5">
      <li><code>KEEP_SERVER</code>: lấy bản Server</li>
      <li><code>KEEP_LOCAL</code>: ghi đè (<code>force</code>)</li>
      <li><code>MERGE_BOTH</code>: gộp cả hai</li>
    </ul>
  </div>
</div>
<div class="col-span-8">

<<< @/snippets/OfflineFirstTaskRepository.kt#conflict-resolve

</div>
</div>

<!--
Khi chọn KEEP_LOCAL hoặc MERGE_BOTH, code cập nhật version = serverVersion và đẩy lại kèm forceOverwrite = true.
-->

---

# Mở rộng: Paging 3 + `RemoteMediator`

<div class="grid grid-cols-12 gap-5 items-center mt-4">
<div class="col-span-6">

```mermaid
flowchart TB
    UI["LazyColumn"] <--> PAGER["Pager (Room)"]
    PAGER <--> MED["RemoteMediator"]
    MED --> API["REST API"]
    MED -->|"@Transaction"| ROOM[("Items + RemoteKeys")]
    ROOM -->|"Invalidate"| PAGER
```

</div>
<div class="col-span-6 space-y-3">
  <div class="bp-panel">
    <h2>Chọn công cụ đúng</h2>
    <ul class="mt-1.5 space-y-2">
      <li><strong>Room <code>Flow</code>:</strong> &lt; vài nghìn dòng (app demo)</li>
      <li><strong>Paging 3:</strong> danh sách rất lớn (Feed, Shop)</li>
      <li>Cần thêm bảng <code>RemoteKeys</code></li>
    </ul>
  </div>
</div>
</div>

<!--
RemoteMediator vẫn tuân thủ SSOT: không trả data trực tiếp lên UI mà lưu vào Room để PagingSource tự invalidate.
-->

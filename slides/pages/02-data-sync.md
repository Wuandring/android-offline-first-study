---
layout: section
---

# Phần 2: Room, Outbox & Conflict
**Phan Ngọc Thức (24120228)**

<!--
*Khoảng 20 giây*

Tiếp nối phần trình bày của bạn Thiện, em sẽ trình bày phần 2 về cách ứng dụng lưu trữ dữ liệu, đồng bộ dữ liệu và xử lý xung đột.

Giả sử chúng ta đang sử dụng một ứng dụng quản lý công việc. Khi điện thoại mất mạng, chúng ta vẫn có thể thêm, sửa hoặc xóa công việc bình thường.

Vậy những thay đổi đó được lưu ở đâu? Khi có mạng trở lại thì ứng dụng biết phải đồng bộ những gì? Và nếu dữ liệu trên server cũng đã thay đổi thì sao?

Đó là ba vấn đề chính mà phần này sẽ giải quyết.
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
*Khoảng 50 giây*

Đầu tiên, nhóm em sử dụng Room để lưu trữ dữ liệu trực tiếp trên điện thoại.

Mọi người có thể hiểu Room giúp ứng dụng làm việc với cơ sở dữ liệu nằm ngay trong thiết bị, nên ngay cả khi mất mạng, ứng dụng vẫn có thể truy cập dữ liệu.

Tuy nhiên, đối với một ứng dụng Offline-First, ngoài những thông tin cơ bản như tên và mô tả công việc, nhóm em cần lưu thêm một số trường để phục vụ đồng bộ.

*Chỉ vào các trường bên trái slide.*

Thứ nhất là ID. Nhóm em sử dụng UUID do chính điện thoại tạo ra để hạn chế trường hợp hai thiết bị tạo công việc bị trùng ID khi đang offline.

Thứ hai là version, tức phiên bản dữ liệu, giúp phát hiện công việc đã bị người khác chỉnh sửa hay chưa.

Thứ ba là isDeleted, dùng để đánh dấu công việc đã bị xóa, để sau này còn thông báo cho server biết.

Thứ tư là syncStatus, cho biết công việc đã đồng bộ, đang chờ đồng bộ hay đang bị xung đột.

Cuối cùng là nhóm trường conflictServer, dùng để lưu lại bản dữ liệu trên server khi xảy ra xung đột, giúp người dùng có thể so sánh hai phiên bản.

Sau khi đã có cấu trúc lưu trữ như vậy, chúng ta sẽ xem ứng dụng thực hiện việc đọc và ghi dữ liệu như thế nào.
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
*Khoảng 45 giây*

Ở đây chúng ta chia thành hai trường hợp là đọc và ghi dữ liệu.

*Chỉ sang bên trái — Read.*

Khi người dùng mở ứng dụng, ứng dụng sẽ lấy dữ liệu có sẵn trong Room để hiển thị ngay.

Sau đó, nếu có kết nối mạng, ứng dụng sẽ lấy dữ liệu mới từ server về cập nhật vào Room. Khi Room thay đổi, giao diện cũng tự động cập nhật thông qua Flow.

Nhờ vậy người dùng không phải nhìn màn hình loading mỗi lần mở ứng dụng.

*Chỉ sang bên phải — Write.*

Còn khi ghi dữ liệu, ví dụ em tạo một công việc tên là “Làm bài tập Android”, ứng dụng sẽ lưu ngay vào Room và hiển thị lên giao diện.

Nếu lúc đó đang mất mạng, công việc sẽ được gắn nhãn “Chờ đồng bộ”.

Cách làm này được gọi là Optimistic UI, tức là giao diện phản hồi ngay sau thao tác của người dùng mà không cần đợi server trả kết quả.

Nhưng có một vấn đề là khi mạng trở lại, làm sao ứng dụng nhớ được trước đó người dùng đã thực hiện những thao tác nào?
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
    <strong>Coalescing:</strong> Tạo rồi xóa offline &rarr; dọn sạch cả 2 bảng → <strong>0 API call</strong>
  </div>
</div>
<div class="col-span-7">

<<< @/snippets/OutboxOperationEntity.kt#outbox-entity

</div>
</div>

<!--
*Khoảng 55 giây*

Để giải quyết vấn đề vừa rồi, nhóm em sử dụng Outbox Pattern.

Mọi người có thể hình dung Outbox giống như hộp thư chờ gửi trong Gmail. Khi chưa có mạng, thư sẽ nằm trong hộp chờ gửi. Khi có mạng trở lại, hệ thống sẽ gửi những thư đó đi.

Trong ứng dụng của nhóm em cũng tương tự. Mỗi khi người dùng thêm, sửa hoặc xóa công việc, ứng dụng sẽ ghi nhận thao tác đó vào một bảng có tên là outbox_operations.

Bảng này lưu loại thao tác, số lần gửi lại và lỗi gần nhất nếu có.

*Chỉ vào ô Coalescing phía dưới.*

Ngoài ra nhóm em còn áp dụng một kỹ thuật gọi là Coalescing, có thể hiểu đơn giản là gộp hoặc loại bỏ những thao tác không cần thiết.

Ví dụ khi đang mất mạng, em tạo một công việc, sau đó em lại xóa chính công việc đó trước khi đồng bộ.

Vì server chưa từng biết công việc này tồn tại nên chúng ta có thể xóa luôn dữ liệu và lệnh đang chờ trên điện thoại.

Kết quả là không cần gọi API lần nào, vừa tiết kiệm tài nguyên vừa tránh những lỗi không cần thiết.

Tuy nhiên, lúc này chúng ta có hai bảng cần cập nhật cùng lúc. Vậy nếu ứng dụng bị tắt đột ngột trong quá trình ghi thì sao?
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
*Khoảng 45 giây*

Giả sử em vừa tạo một công việc. Ứng dụng đã lưu thành công vào bảng Task nhưng chưa kịp ghi vào bảng Outbox thì bị crash.

Khi mở lại ứng dụng, công việc vẫn hiển thị trên điện thoại, nhưng hệ thống lại không biết rằng công việc đó cần được gửi lên server.

Để tránh trường hợp này, nhóm em sử dụng Transaction của Room.

*Chỉ vào đoạn code bên phải.*

Ở đây, hàm saveLocalMutationAndEnqueue được đánh dấu bằng annotation Transaction.

Nguyên tắc của nó là All-or-Nothing, nghĩa là hoặc cả hai thao tác cùng thành công, hoặc nếu một thao tác thất bại thì toàn bộ thay đổi trong transaction sẽ được hoàn tác.

Ngoài ra, nếu một công việc đang chờ tạo mà người dùng tiếp tục chỉnh sửa, hệ thống vẫn chỉ cần giữ một lệnh CREATE với dữ liệu mới nhất.

Như vậy dữ liệu đã được lưu an toàn trên thiết bị. Tiếp theo là quá trình đồng bộ khi có mạng trở lại.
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
  Gặp <strong>409 Conflict</strong> &rarr; gỡ lệnh khỏi Outbox → tránh retry vô tận
</div>

<!--
*Khoảng 45 giây*

*Chỉ theo sơ đồ từ trái sang phải.*

Quá trình đồng bộ của nhóm em được chia thành hai pha. Pha đầu tiên là Push, tức là đẩy những thay đổi từ điện thoại lên server.

Nhìn từ trái sang phải của sơ đồ, khi người dùng tạo hoặc chỉnh sửa công việc, dữ liệu sẽ được lưu vào Room và Outbox trong cùng một Transaction.

Sau đó giao diện hiển thị trạng thái Pending, tức là đang chờ đồng bộ.

Khi có kết nối mạng, SyncEngine sẽ lấy lần lượt các thao tác trong Outbox và gọi API tương ứng. Lệnh nào vào trước sẽ được xử lý trước.

*Chỉ vào hai nhánh cuối sơ đồ.*

Nếu server trả về mã thành công như 200 hoặc 201, ứng dụng sẽ chuyển trạng thái sang SYNCED và xóa lệnh đã xử lý khỏi Outbox.

Còn nếu server trả về mã 409, tức là dữ liệu đang bị xung đột, ứng dụng sẽ lưu lại thông tin xung đột để xử lý riêng.

Chi tiết về lỗi 409 em sẽ trình bày ở những slide tiếp theo.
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
  Chỉ ghi đè dòng <code>SYNCED</code> &mdash; bảo vệ tuyệt đối thay đổi chưa đồng bộ
</div>

<!--
*Khoảng 45 giây*

Sau khi đẩy dữ liệu lên server, chúng ta đến pha thứ hai là Pull, tức là lấy dữ liệu mới từ server về điện thoại.

Tuy nhiên, nếu cứ lấy toàn bộ dữ liệu trên server ghi đè xuống điện thoại thì có thể làm mất những thay đổi mà người dùng vừa thực hiện.

Ví dụ trên server đang có công việc tên là “Làm bài tập”, nhưng em vừa sửa trên điện thoại thành “Làm bài tập Android” và chưa kịp đồng bộ.

Nếu lúc này ứng dụng lấy bản cũ từ server về ghi đè thì phần chỉnh sửa của em sẽ bị mất.

*Chỉ vào hình thoi giữa sơ đồ.*

Vì vậy, trước khi cập nhật, ứng dụng sẽ kiểm tra trạng thái của từng công việc.

Nếu công việc đã đồng bộ thì có thể cập nhật từ server.

Nếu đang chờ đồng bộ hoặc đang có xung đột thì giữ nguyên dữ liệu trên điện thoại.

Còn nếu đây là công việc mới chưa có trên thiết bị thì ứng dụng sẽ thêm vào Room.

Đây chính là cơ chế Safe Pull Merge.

Vậy trong trường hợp cả điện thoại và server đều chỉnh sửa cùng một công việc thì chúng ta nên giữ phiên bản nào?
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
  Nhóm chọn <strong>Optimistic Locking (HTTP 409)</strong> — 3 lựa chọn cho user
</div>

<!--
*Khoảng 60 giây*

Giả sử em và một bạn khác cùng chỉnh sửa một công việc. Em sửa trên điện thoại khi đang mất mạng, còn bạn kia đã sửa và lưu thành công lên server.

Khi em kết nối mạng trở lại, hệ thống sẽ có hai phiên bản khác nhau của cùng một công việc. Đây được gọi là Conflict, hay xung đột dữ liệu.

Để giải quyết vấn đề này, có bốn hướng tiếp cận phổ biến.

*Chỉ lần lượt từng dòng trong bảng.*

Cách thứ nhất là Last-Write-Wins, ai sửa sau thì lấy dữ liệu của người đó. Cách này đơn giản nhưng có thể làm mất dữ liệu, đặc biệt khi đồng hồ giữa các thiết bị bị lệch.

Cách thứ hai là Server-Wins hoặc Client-Wins, tức là luôn ưu tiên một phía. Cách này dễ triển khai nhưng có thể ghi đè mất những chỉnh sửa quan trọng của phía còn lại.

Cách thứ ba là Optimistic Locking, tức là kiểm tra phiên bản dữ liệu trước khi cho phép cập nhật.

Cách cuối cùng là gộp dữ liệu theo từng trường hoặc sử dụng các cấu trúc dữ liệu hỗ trợ đồng bộ như CRDT. Cách này linh hoạt hơn nhưng việc triển khai cũng phức tạp hơn.

Trong ứng dụng này, nhóm em lựa chọn Optimistic Locking vì có thể phát hiện sự khác biệt về phiên bản và cho phép người dùng chủ động quyết định giữ dữ liệu nào.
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
*Khoảng 50 giây*

*Nói chậm ở đoạn so sánh phiên bản 1 và 2.*

Để giải thích rõ hơn về Optimistic Locking, em sẽ lấy một ví dụ cụ thể.

Ban đầu, điện thoại và server đều đang có một công việc ở phiên bản số 1.

Sau đó điện thoại của em mất mạng. Trong thời gian này, một người khác chỉnh sửa công việc trên server, khiến phiên bản trên server tăng lên số 2.

Trong khi đó, em vẫn đang chỉnh sửa dựa trên phiên bản số 1.

Khi có mạng trở lại, điện thoại gửi yêu cầu cập nhật lên server và thông báo rằng em đang chỉnh sửa dựa trên phiên bản số 1.

Server kiểm tra thấy phiên bản hiện tại đã là số 2 nên từ chối cập nhật và trả về mã HTTP 409 Conflict.

*Chỉ vào đoạn code.*

Khi nhận được lỗi này, SyncEngine sẽ thực hiện ba việc.

Đầu tiên là lấy dữ liệu mới nhất mà server trả về, tiếp theo là lưu dữ liệu đó vào Room và đánh dấu trạng thái CONFLICT.

Cuối cùng là xóa lệnh đang chờ khỏi Outbox.

Lý do phải xóa là vì đây là lỗi xung đột phiên bản. Nếu cứ gửi lại cùng một yêu cầu thì server vẫn sẽ từ chối, dẫn đến việc thử lại vô tận.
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
*Khoảng 50 giây*

Sau khi phát hiện xung đột, ứng dụng sẽ hiển thị cả hai phiên bản để người dùng so sánh và đưa ra quyết định.

Ví dụ trên điện thoại của em, công việc có tên là “Làm bài tập Android”, còn trên server đã được đổi thành “Làm bài tập Kotlin”.

Lúc này người dùng có ba lựa chọn.

*Chỉ vào từng lựa chọn.*

Thứ nhất là KEEP_SERVER, tức là chấp nhận bản trên server. Khi đó tên công việc sẽ là “Làm bài tập Kotlin”.

Thứ hai là KEEP_LOCAL, tức là giữ bản trên điện thoại. Khi đó ứng dụng sẽ gửi lại yêu cầu ghi đè lên server với nội dung “Làm bài tập Android”.

Thứ ba là MERGE_BOTH, tức là gộp nội dung của cả hai phiên bản. Trong ứng dụng demo, nhóm em thực hiện bằng cách ghép hai tiêu đề và giữ lại nội dung mô tả của hai phía.

Với hai lựa chọn cuối, ứng dụng sẽ cập nhật lại phiên bản dữ liệu và tạo một lệnh đồng bộ mới để gửi lên server.

Như vậy, người dùng có thể chủ động lựa chọn cách xử lý phù hợp với nhu cầu của mình.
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
*Khoảng 40 giây*

Cuối cùng là hướng mở rộng khi ứng dụng có số lượng dữ liệu lớn.

Với ứng dụng quản lý công việc của nhóm em hiện tại, số lượng dữ liệu tương đối nhỏ nên sử dụng Room kết hợp với Flow là đủ.

Tuy nhiên, nếu chúng ta xây dựng một ứng dụng như Facebook hoặc Shopee với hàng chục nghìn bài viết hay sản phẩm, việc tải toàn bộ dữ liệu cùng lúc sẽ tốn bộ nhớ và làm ứng dụng chậm đi.

Trong trường hợp đó, chúng ta có thể sử dụng Paging 3 để chia dữ liệu thành từng trang. Khi người dùng cuộn xuống, ứng dụng mới tải thêm dữ liệu cần thiết.

*Chỉ vào sơ đồ bên trái.*

RemoteMediator sẽ đóng vai trò trung gian, lấy dữ liệu từ server về và lưu vào Room. Giao diện vẫn tiếp tục đọc dữ liệu từ Room.

Nhờ vậy, dù có mở rộng sang phân trang thì kiến trúc Single Source of Truth mà bạn Thiện đã trình bày ở phần đầu vẫn được giữ nguyên.

*Kết thúc và chuyển cho Quân.*

Tóm lại, trong phần 2, Room giúp lưu trữ dữ liệu trên thiết bị, Outbox giúp ghi nhớ những thao tác cần đồng bộ, còn Optimistic Locking giúp phát hiện và xử lý xung đột dữ liệu.

Vậy làm thế nào để các tác vụ đồng bộ này có thể chạy nền, chạy đồng thời mà vẫn đảm bảo giao diện hoạt động mượt mà?

Sau đây em xin nhường lại cho bạn Quân trình bày phần 3 về Coroutines và Flow.
-->

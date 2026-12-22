---
layout: section
---

<div class="chapter">02</div>

# Lưu trên máy, gửi khi có mạng

<div class="question">Nếu hai người cùng sửa “Làm bài tập Android”, bản nào sẽ được giữ?</div><div class="byline">Phan Ngọc Thức · 24120228</div>

<!--
*Khoảng 20 giây*

Tiếp nối phần trình bày của bạn Thiện, em sẽ trình bày phần 2 về cách ứng dụng lưu trữ dữ liệu, đồng bộ dữ liệu và xử lý xung đột.

Giả sử chúng ta đang sử dụng một ứng dụng quản lý công việc. Khi điện thoại mất mạng, chúng ta vẫn có thể thêm, sửa hoặc xóa công việc bình thường.

Vậy những thay đổi đó được lưu ở đâu? Khi có mạng trở lại thì ứng dụng biết phải đồng bộ những gì? Và nếu dữ liệu trên server cũng đã thay đổi thì sao?

Đó là ba vấn đề chính mà phần này sẽ giải quyết.
-->

---

<div class="folio"><b>Android Offline-First</b><span>Room và Outbox</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Room lưu gì ngoài tên công việc?

<div class="sample"><div class="explain"><h2>Nhận diện công việc</h2><p>Máy tự tạo mã UUID cho từng việc. Trường version cho biết bạn sửa từ bản nào</p><h2>Theo dõi thay đổi</h2><p>isDeleted đánh dấu việc đã xóa. syncStatus cho biết việc nào còn chờ gửi</p></div>
<div class="source">
<div class="eyebrow">TaskEntity.kt<span>Kotlin</span></div>

```kotlin {1|4}
@PrimaryKey val id: String,
val version: Int,
val isDeleted: Boolean = false,
val syncStatus: SyncStatus = SyncStatus.SYNCED,
val conflictServerTitle: String? = null,
```

</div>
</div>

<div class="insight">Khi hai bản khác nhau, nhóm trường conflictServer lưu bản server để bạn đối chiếu</div>

<!--
*Khoảng 50 giây*

Đầu tiên, nhóm em sử dụng Room để lưu trữ dữ liệu trực tiếp trên điện thoại.

Mọi người có thể hiểu Room giúp ứng dụng làm việc với cơ sở dữ liệu nằm ngay trong thiết bị, nên ngay cả khi mất mạng, ứng dụng vẫn có thể truy cập dữ liệu.

Tuy nhiên, đối với một ứng dụng Offline-First, ngoài những thông tin cơ bản như tên và mô tả công việc, nhóm em cần lưu thêm một số trường để phục vụ đồng bộ.

*Chỉ vào các trường bên phải slide.*

Thứ nhất là ID. Nhóm em sử dụng UUID do chính điện thoại tạo ra để hạn chế trường hợp hai thiết bị tạo công việc bị trùng ID khi đang offline.

Thứ hai là version, tức phiên bản dữ liệu, giúp phát hiện công việc đã bị người khác chỉnh sửa hay chưa.

Thứ ba là isDeleted, dùng để đánh dấu công việc đã bị xóa, để sau này còn thông báo cho server biết.

Thứ tư là syncStatus, cho biết công việc đã đồng bộ, đang chờ đồng bộ hay đang bị xung đột.

Cuối cùng là nhóm trường conflictServer, dùng để lưu lại bản dữ liệu trên server khi xảy ra xung đột, giúp người dùng có thể so sánh hai phiên bản.

Sau khi đã có cấu trúc lưu trữ như vậy, chúng ta sẽ xem ứng dụng thực hiện việc đọc và ghi dữ liệu như thế nào.
-->

---

<div class="folio"><b>Android Offline-First</b><span>Room và Outbox</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Vừa bấm Lưu, bạn đã thấy công việc mới

<div class="columns"><div class="unit"><div class="eyebrow">01</div><h2>Khi mở danh sách</h2><p>Ứng dụng đọc từ Room trước, rồi lấy bản mới từ server nếu có mạng</p></div><div class="unit"><div class="eyebrow">02</div><h2>Khi thêm công việc</h2><p>Room lưu “Làm bài tập Android” và lệnh cần gửi cùng lúc</p></div></div><div class="pathway"><strong>Bấm Lưu</strong><span>→</span><strong>Hiện trên máy</strong><span>→</span><strong>Chờ đồng bộ</strong></div>

<div class="insight">Giao diện phản hồi ngay cả khi server chưa trả lời • Đây là cách Optimistic UI hoạt động</div>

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

<div class="folio"><b>Android Offline-First</b><span>Room và Outbox</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Outbox nhớ những gì cần gửi

| Bạn làm gì khi mất mạng?|Trong Outbox|Khi có mạng |
| :---|:---|:--- |
| Tạo “Làm bài tập”|CREATE|Gửi lệnh tạo |
| Đổi tên thành “Làm bài tập Android”|Vẫn một CREATE|Gửi tên mới nhất |
| Xóa trước khi từng gửi|Trống|Không cần gọi API cho việc này |

<div class="insight">Gộp lệnh (coalescing) giúp tránh gửi những thay đổi đã bị hủy</div>

<!--
*Khoảng 55 giây*

Để giải quyết vấn đề vừa rồi, nhóm em sử dụng Outbox Pattern.

Mọi người có thể hình dung Outbox giống như hộp thư chờ gửi trong Gmail. Khi chưa có mạng, thư sẽ nằm trong hộp chờ gửi. Khi có mạng trở lại, hệ thống sẽ gửi những thư đó đi.

Trong ứng dụng của nhóm em cũng tương tự. Mỗi khi người dùng thêm, sửa hoặc xóa công việc, ứng dụng sẽ ghi nhận thao tác đó vào một bảng có tên là outbox_operations.

Bảng này lưu loại thao tác, số lần gửi lại và lỗi gần nhất nếu có.

*Chỉ vào dòng cuối bảng.*

Ngoài ra nhóm em còn áp dụng một kỹ thuật gọi là Coalescing, có thể hiểu đơn giản là gộp hoặc loại bỏ những thao tác không cần thiết.

Ví dụ khi đang mất mạng, em tạo một công việc, sau đó em lại xóa chính công việc đó trước khi đồng bộ.

Vì server chưa từng biết công việc này tồn tại nên chúng ta có thể xóa luôn dữ liệu và lệnh đang chờ trên điện thoại.

Kết quả là không cần gọi API lần nào, vừa tiết kiệm tài nguyên vừa tránh những lỗi không cần thiết.

Tuy nhiên, lúc này chúng ta có hai bảng cần cập nhật cùng lúc. Vậy nếu ứng dụng bị tắt đột ngột trong quá trình ghi thì sao?
-->

---

<div class="folio"><b>Android Offline-First</b><span>Room và Outbox</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Nếu ứng dụng tắt giữa hai lần ghi thì sao?

<div class="sample"><div class="explain"><h2>Bảng tasks</h2><p>Lưu nội dung công việc để bạn xem lại trên máy</p><h2>Bảng outbox_operations</h2><p>Lưu lệnh CREATE để ứng dụng nhớ gửi công việc lên server</p></div>
<div class="source">
<div class="eyebrow">TaskDao.kt<span>Kotlin</span></div>

```kotlin {1|3-4}
@Transaction
suspend fun saveLocalMutationAndEnqueue(…) {
    upsert(task)
    insertOutboxOp(
        OutboxOperationEntity(
            taskId = task.id, opType = opType
        )
    )
}
```

</div>
</div>

<div class="insight">Với @Transaction, Room lưu cả hai thay đổi hoặc hoàn tác cả hai</div>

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

<div class="folio"><b>Android Offline-First</b><span>Room và Outbox</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Gửi thay đổi lên server

<div class="pathway"><strong>Outbox</strong><span>→</span><strong>SyncEngine</strong><span>→</span><strong>Server</strong></div><div class="columns"><div class="unit"><div class="eyebrow">01</div><h2>200 hoặc 201</h2><p>Server đã nhận thay đổi → ứng dụng gỡ lệnh đã gửi khỏi Outbox</p></div><div class="unit"><div class="eyebrow">02</div><h2>409 do hai bản khác nhau</h2><p>Ứng dụng giữ cả hai bản để bạn so sánh và dừng gửi lại lệnh cũ</p></div></div>

<div class="insight">SyncEngine đọc các lệnh theo thứ tự và gửi lần lượt từng lệnh</div>

<!--
*Khoảng 45 giây*

*Chỉ theo sơ đồ từ trái sang phải.*

Quá trình đồng bộ của nhóm em được chia thành hai pha. Pha đầu tiên là Push, tức là đẩy những thay đổi từ điện thoại lên server.

Khi người dùng tạo hoặc chỉnh sửa công việc, dữ liệu sẽ được lưu vào Room và Outbox trong cùng một Transaction.

Sau đó giao diện hiển thị trạng thái Pending, tức là đang chờ đồng bộ.

Khi có kết nối mạng, SyncEngine sẽ lấy lần lượt các thao tác trong Outbox và gọi API tương ứng. Lệnh nào vào trước sẽ được xử lý trước.

*Chỉ vào hai kết quả bên dưới.*

Nếu server trả về mã thành công như 200 hoặc 201, ứng dụng sẽ chuyển trạng thái sang SYNCED và xóa lệnh đã xử lý khỏi Outbox.

Còn nếu server trả về mã 409, tức là dữ liệu đang bị xung đột, ứng dụng sẽ lưu lại thông tin xung đột để xử lý riêng.

Chi tiết về lỗi 409 em sẽ trình bày ở những slide tiếp theo.
-->

---

<div class="folio"><b>Android Offline-First</b><span>Room và Outbox</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Tải về mà không mất phần vừa sửa

<div class="sample"><div class="explain"><h2>Chưa có hoặc đã đồng bộ</h2><p>Có thể lấy dữ liệu từ server để cập nhật Room</p><h2>Đang chờ gửi hoặc có xung đột</h2><p>Giữ lại bản trên điện thoại để bạn không mất phần vừa sửa</p></div>
<div class="source">
<div class="eyebrow">SyncEngine.kt<span>Kotlin</span></div>

```kotlin {2-3}
val canOverwrite =
    local == null ||
    local.syncStatus == SyncStatus.SYNCED
```

</div>
</div>

<div class="insight">Ví dụ, bản cũ <s>Làm bài tập</s> trên server sẽ không ghi đè tên mới <mark>Làm bài tập Android</mark> đang chờ gửi</div>

<!--
*Khoảng 45 giây*

Sau khi đẩy dữ liệu lên server, chúng ta đến pha thứ hai là Pull, tức là lấy dữ liệu mới từ server về điện thoại.

Tuy nhiên, nếu cứ lấy toàn bộ dữ liệu trên server ghi đè xuống điện thoại thì có thể làm mất những thay đổi mà người dùng vừa thực hiện.

Ví dụ trên server đang có công việc tên là “Làm bài tập”, nhưng em vừa sửa trên điện thoại thành “Làm bài tập Android” và chưa kịp đồng bộ.

Nếu lúc này ứng dụng lấy bản cũ từ server về ghi đè thì phần chỉnh sửa của em sẽ bị mất.

*Chỉ vào điều kiện canOverwrite.*

Vì vậy, trước khi cập nhật, ứng dụng sẽ kiểm tra trạng thái của từng công việc.

Nếu công việc đã đồng bộ thì có thể cập nhật từ server.

Nếu đang chờ đồng bộ hoặc đang có xung đột thì giữ nguyên dữ liệu trên điện thoại.

Còn nếu đây là công việc mới chưa có trên thiết bị thì ứng dụng sẽ thêm vào Room.

Đây chính là cơ chế Safe Pull Merge.

Vậy trong trường hợp cả điện thoại và server đều chỉnh sửa cùng một công việc thì chúng ta nên giữ phiên bản nào?
-->

---

<div class="folio"><b>Android Offline-First</b><span>Room và Outbox</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Hai người cùng sửa, ai quyết định bản cuối?

| Cách xử lý|Quy tắc|Điểm cần cân nhắc |
| :---|:---|:--- |
| Lấy bản sửa sau|So thời gian cập nhật|Đồng hồ hai máy có thể lệch |
| Ưu tiên một phía|Luôn lấy bản máy hoặc server|Có thể mất nội dung bên kia |
| **Kiểm tra phiên bản**|**Báo khi bản gốc đã thay đổi**|**Cần cho người dùng chọn** |
| Gộp từng trường|Kết hợp các thay đổi|Cần quy tắc cho từng loại dữ liệu |

<div class="insight">Nhóm chọn Optimistic Locking để phát hiện hai người đang sửa từ các phiên bản khác nhau</div>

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

<div class="folio"><b>Android Offline-First</b><span>Room và Outbox</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Vì sao server trả về HTTP 409?

<div class="pathway"><strong>Máy đang sửa bản 1</strong><span>→</span><strong>Server đã có bản 2</strong><span>→</span><strong class="conflict">HTTP 409</strong></div><div class="columns"><div class="unit"><div class="eyebrow">01</div><h2>Trên điện thoại</h2><p>Bạn đổi tên thành “Làm bài tập Android” khi đang mất mạng</p></div><div class="unit"><div class="eyebrow">02</div><h2>Trên server</h2><p>Một bạn khác đã đổi tên thành “Làm bài tập Kotlin” và lưu trước</p></div></div>

<div class="insight">Gửi lại nguyên yêu cầu vẫn dựa trên bản 1 → ứng dụng cần đối chiếu hai bản trước</div>

<!--
*Khoảng 50 giây*

*Nói chậm ở đoạn so sánh phiên bản 1 và 2.*

Để giải thích rõ hơn về Optimistic Locking, em sẽ lấy một ví dụ cụ thể.

Ban đầu, điện thoại và server đều đang có một công việc ở phiên bản số 1.

Sau đó điện thoại của em mất mạng. Trong thời gian này, một người khác chỉnh sửa công việc trên server, khiến phiên bản trên server tăng lên số 2.

Trong khi đó, em vẫn đang chỉnh sửa dựa trên phiên bản số 1.

Khi có mạng trở lại, điện thoại gửi yêu cầu cập nhật lên server và thông báo rằng em đang chỉnh sửa dựa trên phiên bản số 1.

Server kiểm tra thấy phiên bản hiện tại đã là số 2 nên từ chối cập nhật và trả về mã HTTP 409 Conflict.

*Chỉ vào hai phiên bản trên sơ đồ.*

Trước tiên, SyncEngine kiểm tra xem server đã lưu thay đổi của mình ở lần gửi trước chưa. Nếu đúng thì ứng dụng đối chiếu lại phiên bản. Nếu hai bên thực sự sửa khác nhau như trong ví dụ này, SyncEngine sẽ thực hiện ba việc.

Đầu tiên là lấy dữ liệu mới nhất mà server trả về, tiếp theo là lưu dữ liệu đó vào Room và đánh dấu trạng thái CONFLICT.

Cuối cùng là xóa lệnh đang chờ khỏi Outbox.

Lý do phải xóa là vì đây là lỗi xung đột phiên bản. Nếu cứ gửi lại cùng một yêu cầu thì server vẫn sẽ từ chối, dẫn đến việc thử lại vô tận.
-->

---

<div class="folio"><b>Android Offline-First</b><span>Room và Outbox</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Bạn muốn giữ tên nào?

| Lựa chọn|Tên sau khi chọn|Ứng dụng làm gì? |
| :---|:---|:--- |
| Giữ bản server|Làm bài tập Kotlin|Cập nhật Room |
| Giữ bản máy|Làm bài tập Android|Gửi bản trên máy lên server |
| Gộp cả hai|Làm bài tập Android &#124; Làm bài tập Kotlin|Gửi tiêu đề đã ghép |

<div class="insight">Khi giữ bản máy hoặc gộp, ứng dụng tạo lệnh cập nhật mới và cho phép ghi đè</div>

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

<div class="folio"><b>Android Offline-First</b><span>Room và Outbox</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Nếu danh sách có hàng nghìn công việc?

<div class="pathway"><strong>Cuộn xuống</strong><span>→</span><strong>Tải trang tiếp theo</strong><span>→</span><strong>Lưu vào Room</strong></div><div class="columns"><div class="unit"><div class="eyebrow">01</div><h2>Ứng dụng hiện tại</h2><p>Danh sách nhỏ nên Room và Flow đã đủ để cập nhật màn hình</p></div><div class="unit"><div class="eyebrow">02</div><h2>Khi cần phân trang</h2><p>Paging 3 dùng RemoteMediator để tải thêm dữ liệu và lưu vị trí đọc tiếp</p></div></div>

<div class="insight">Dù tải từng trang, giao diện vẫn đọc dữ liệu từ Room</div>

<!--
*Khoảng 40 giây*

Cuối cùng là hướng mở rộng khi ứng dụng có số lượng dữ liệu lớn.

Với ứng dụng quản lý công việc của nhóm em hiện tại, số lượng dữ liệu tương đối nhỏ nên sử dụng Room kết hợp với Flow là đủ.

Tuy nhiên, nếu chúng ta xây dựng một ứng dụng như Facebook hoặc Shopee với hàng chục nghìn bài viết hay sản phẩm, việc tải toàn bộ dữ liệu cùng lúc sẽ tốn bộ nhớ và làm ứng dụng chậm đi.

Trong trường hợp đó, chúng ta có thể sử dụng Paging 3 để chia dữ liệu thành từng trang. Khi người dùng cuộn xuống, ứng dụng mới tải thêm dữ liệu cần thiết.

*Chỉ vào sơ đồ phía trên.*

RemoteMediator sẽ đóng vai trò trung gian, lấy dữ liệu từ server về và lưu vào Room. Giao diện vẫn tiếp tục đọc dữ liệu từ Room.

Nhờ vậy, dù có mở rộng sang phân trang thì kiến trúc Single Source of Truth mà bạn Thiện đã trình bày ở phần đầu vẫn được giữ nguyên.

*Kết thúc và chuyển cho Quân.*

Tóm lại, trong phần 2, Room giúp lưu trữ dữ liệu trên thiết bị, Outbox giúp ghi nhớ những thao tác cần đồng bộ, còn Optimistic Locking giúp phát hiện và xử lý xung đột dữ liệu.

Vậy làm thế nào để các tác vụ đồng bộ này có thể chạy nền, chạy đồng thời mà vẫn đảm bảo giao diện hoạt động mượt mà?

Sau đây em xin nhường lại cho bạn Quân trình bày phần 3 về Coroutines và Flow.
-->

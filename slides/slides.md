---
theme: default
title: Android Offline-First & Async Architecture
info: |
  Chuyên đề nâng cao — Nhóm 4 thành viên
  Room, Outbox Pattern, Coroutines/Flow, WorkManager, Hilt & Compose
fonts:
  sans: Plus Jakarta Sans
  mono: JetBrains Mono
drawings:
  persist: false
transition: slide-left
colorSchema: light
layout: cover
---

<div class="mast"><b>Android Jetpack</b><span>Ứng dụng quản lý công việc</span></div>

# Android <em>Offline-First</em>

<div class="question">Mất mạng rồi, mình còn lưu được công việc không?</div>

<div class="credits">
  <div class="grid grid-cols-2 gap-x-6 gap-y-1.5">
    <div><strong>Phan Ngọc Thức</strong> (24120228)</div>
    <div><strong>Tống Phúc Thiện</strong> (24120141)</div>
    <div><strong>Nguyễn Lê Minh Quân</strong> (24120219)</div>
    <div><strong>Bùi Phương Nam</strong> (24120502)</div>
  </div>
</div>

<!--
Mở đầu (Thiện — ~1 phút):
Chào các bạn! Giả sử đang ghi việc cần làm mà Wi-Fi đột nhiên mất, bạn có muốn phải nhập lại từ đầu không? Hôm nay nhóm mình sẽ demo cách Android lưu và đồng bộ dữ liệu.
Nhóm gồm 4 thành viên: Phan Ngọc Thức, Nguyễn Lê Minh Quân, Bùi Phương Nam và em là Tống Phúc Thiện.
Các ví dụ Kotlin được rút gọn từ ứng dụng của nhóm.
-->

---

<div class="folio"><b>Android Offline-First</b><span>Lộ trình</span><i>{{ $page }} / {{ $nav.total }}</i></div>

# Từ lúc bấm Lưu đến khi có mạng trở lại

| Phần|Câu hỏi|Trình bày |
| :---|:---|:--- |
| 01|Mất mạng thì ứng dụng đọc dữ liệu ở đâu?|Tống Phúc Thiện |
| 02|Làm sao để hai máy cùng sửa mà không mất dữ liệu?|Phan Ngọc Thức |
| 03|Ứng dụng xử lý nhiều việc cùng lúc thế nào?|Nguyễn Lê Minh Quân |
| 04|Ai gửi thay đổi khi mình đã thoát ứng dụng?|Bùi Phương Nam |
| 05|Thử ngay trên máy ảo Android|Cả nhóm |

<!--
Cùng theo dõi một công việc từ lúc tạo trên máy đến lúc đồng bộ với server.
-->

---
src: ./pages/01-architecture.md
---

---
src: ./pages/02-data-sync.md
---

---
src: ./pages/03-coroutines-flow.md
---

---
src: ./pages/04-workmanager-testing.md
---

---
src: ./pages/05-demo-qa.md
---

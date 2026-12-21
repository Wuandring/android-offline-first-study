---
theme: default
title: Android Offline-First & Async Architecture
info: |
  Chuyên đề nâng cao — Nhóm 4 thành viên.
  Room, Outbox Pattern, Coroutines/Flow, WorkManager, Hilt & Compose.
fonts:
  sans: Plus Jakarta Sans
  mono: JetBrains Mono
drawings:
  persist: false
transition: slide-left
colorSchema: light
layout: cover
---

# Android Offline-First
## & Xử lý bất đồng bộ nâng cao (Jetpack)

<div class="mt-6 flex flex-wrap gap-2">
  <span class="bp-badge bp-badge-teal">SSOT</span>
  <span class="bp-badge bp-badge-synced">Room + Outbox</span>
  <span class="bp-badge bp-badge-offline">Coroutines & Flow</span>
  <span class="bp-badge bp-badge-pending">WorkManager</span>
  <span class="bp-badge bp-badge-conflict">HTTP 409</span>
</div>

<div class="mt-8 bp-panel text-sm">
  <div class="grid grid-cols-2 gap-x-6 gap-y-1.5">
    <div><strong>Phan Ngọc Thức</strong> (24120228) &mdash; <em>Nhóm trưởng</em></div>
    <div><strong>Tống Phúc Thiện</strong> (24120141)</div>
    <div><strong>Nguyễn Lê Minh Quân</strong> (24120219)</div>
    <div><strong>Bùi Phương Nam</strong> (24120502)</div>
  </div>
</div>

<!--
Mở đầu (Thiện — ~1 phút):
Chào thầy/cô và các bạn. Hôm nay nhóm em trình bày chuyên đề "Thiết kế kiến trúc ứng dụng Android Offline-First và xử lý bất đồng bộ nâng cao với Jetpack Architecture Components".
Nhóm gồm 4 thành viên: Phan Ngọc Thức (nhóm trưởng), Nguyễn Lê Minh Quân, Bùi Phương Nam và em là Tống Phúc Thiện.
Điểm đặc biệt: toàn bộ code Kotlin trên slide được nhúng trực tiếp từ ứng dụng Android Demo đang chạy thật cùng Node.js Mock Server.
-->

---

# Lộ trình trình bày

| Phần | Trọng tâm | Phụ trách |
| :--- | :--- | :--- |
| **1** | Kiến trúc Offline-First, SSOT, UDF & Process Death | **Tống Phúc Thiện** |
| **2** | Room, Outbox Pattern & Conflict HTTP 409 | **Nguyễn Lê Minh Quân** |
| **3** | Coroutines, `Mutex`, Flow & `callbackFlow` | **Phan Ngọc Thức (NT)** |
| **4** | WorkManager bền bỉ, Edge Cases & Testing | **Bùi Phương Nam** |
| **5** | Live Demo 5 kịch bản & Q&A | **Cả nhóm** |

<!--
Slide lộ trình: giới thiệu ngắn gọn 5 phần theo mạch Kiến trúc -> Dữ liệu -> Bất đồng bộ -> Tác vụ nền/Kiểm thử -> Live Demo (5') & Q&A (3').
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

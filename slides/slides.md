---
theme: default
title: Thiết kế kiến trúc Android Offline-First & Xử lý bất đồng bộ nâng cao
info: |
  Chuyên đề nâng cao — Nhóm 4 thành viên.
  Jetpack Architecture Components: Room, Coroutines/Flow, WorkManager, Hilt & Compose.
fonts:
  sans: Plus Jakarta Sans
  mono: JetBrains Mono
drawings:
  persist: false
transition: slide-left
colorSchema: light
layout: cover
---

# Thiết kế kiến trúc Android Offline-First
## & Xử lý bất đồng bộ nâng cao với Jetpack Architecture Components

<div class="mt-6 flex flex-wrap gap-2">
  <span class="bp-badge bp-badge-teal">Clean Architecture + SSOT</span>
  <span class="bp-badge bp-badge-synced">Room + Outbox Pattern</span>
  <span class="bp-badge bp-badge-offline">Coroutines & Flow</span>
  <span class="bp-badge bp-badge-pending">WorkManager</span>
  <span class="bp-badge bp-badge-conflict">Conflict Resolution</span>
</div>

<div class="mt-8 bp-panel text-sm">
  <strong>Nhóm thực hiện (4 thành viên):</strong>
  TV 1 (Kiến trúc & UI) &bull; TV 2 (Data & Sync) &bull; TV 3 (Coroutines & Flow) &bull; TV 4 (WorkManager & QA)
</div>

<!--
Lời dẫn mở đầu (TV 1):
Chào thầy/cô và các bạn. Hôm nay nhóm 4 trình bày chuyên đề nâng cao: Thiết kế kiến trúc ứng dụng Android Offline-First và xử lý bất đồng bộ nâng cao với Jetpack Architecture Components.
Điểm đặc biệt của bài trình bày là toàn bộ đoạn code trong slide được nhúng trực tiếp từ ứng dụng Android Demo đang chạy thật cùng Mock Server.
-->

---

# Lộ trình trình bày & Phân công 4 thành viên

| Phần | Nội dung trọng tâm | Thành viên phụ trách | Thành phần Demo liên quan |
| :--- | :--- | :--- | :--- |
| **Phần 1** | Kiến trúc Offline-First, SSOT, UDF & Process Death | **TV 1 (Team Lead)** | `TaskListScreen`, `TaskListUiState` |
| **Phần 2** | Room nâng cao, Outbox Pattern, Optimistic UI & Conflict | **TV 2 (Data & Sync)** | `TaskDao`, `OfflineFirstTaskRepository` |
| **Phần 3** | Structured Concurrency, `Mutex`, Flow Operators & `callbackFlow` | **TV 3 (Async & Flow)** | `TaskListViewModel`, `NetworkMonitor`, `RetryPolicy` |
| **Phần 4** | WorkManager bền bỉ, Edge Cases & Kiểm thử (`Turbine`, Robolectric) | **TV 4 (Worker & QA)** | `SyncWorker`, `SyncScheduler`, Unit Tests |
| **Phần 5** | Live Demo 5 kịch bản & Q&A phản biện | **Cả nhóm** | `android-app` + `mock-server` |

<!--
Slide lộ trình giới thiệu cấu trúc 5 phần rõ ràng để người nghe theo dõi mạch logic từ Kiến trúc -> Dữ liệu -> Bất đồng bộ -> Tác vụ nền/Kiểm thử -> Demo thực tế.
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

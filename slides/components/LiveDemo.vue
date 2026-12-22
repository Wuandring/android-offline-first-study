<script setup lang="ts">
import { useIsSlideActive } from '@slidev/client'
import { ref } from 'vue'

const visible = useIsSlideActive()
const active = 'https://offline-first-nhom4.onrender.com/'
const original = 'https://appetize.io/app/b_tun5uyjmxa4gyb5mvlqqaml5om'
const key = 'offline-first:appetize-build'
const valid = (url: string) => /^https:\/\/appetize\.io\/app\/[a-zA-Z0-9_-]+$/.test(url)
const app = ref(original)
try {
  const saved = sessionStorage.getItem(key)
  if (saved && valid(saved)) app.value = saved
} catch { /* Storage may be disabled in private browsing. */ }
function changeApp() {
  const value = window.prompt('Dán Play URL của nhóm. Để trống để dùng lại bản gốc.', app.value)
  if (value === null) return
  const url = value.trim() ? value.trim().split(/[?#]/)[0].replace(/\/$/, '') : original
  if (!valid(url)) {
    window.alert('Hãy dùng Play URL dạng https://appetize.io/app/…')
    return
  }
  app.value = url
  try { sessionStorage.setItem(key, url) } catch { /* Keep the in-memory selection. */ }
}
</script>

<template>
  <div class="demo" @click.stop @keydown.stop>
      <div class="bar">
        <a :href="active" target="_blank" rel="noopener noreferrer">{{ active }}</a>
        <button type="button" @click="changeApp">Đổi link Android</button>
        <a class="android" :href="app" target="_blank" rel="noopener noreferrer">Mở Android ↗</a>
      </div>
      <div class="panel">
        <iframe v-if="visible" :src="active" title="Mock server và HTTP log" referrerpolicy="no-referrer"
          sandbox="allow-scripts allow-same-origin allow-modals" />
      </div>
      <small>{{ app === original ? 'Bản gốc' : 'Link riêng trong tab này' }} • Ứng dụng tự kết nối với Render</small>
  </div>
</template>

<style scoped>
.demo { font: 16px/1.4 Arial, sans-serif; }
.bar { display: flex; gap: 12px; align-items: center; margin: 8px 0; }
button { color: var(--green); border: 1px solid var(--green); border-radius: 6px; padding: 6px 12px; }
a.android { background: var(--green); color: white; padding: 7px 14px; border-radius: 6px; }
a:first-child { flex: 1; color: var(--ink); user-select: text; }
.panel { height: 286px; overflow: hidden; border: 1px solid var(--rule); border-radius: 10px; }
iframe { width: 133.333%; max-width: none; height: 133.333%; transform: scale(.75); transform-origin: 0 0; border: 0; }
small { display: block; margin-top: 8px; font-size: 15px; }
</style>

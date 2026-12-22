<script setup lang="ts">
import { ref } from 'vue'
import { useIsSlideActive } from '@slidev/client'

const visible = useIsSlideActive()
const active = 'https://offline-first-nhom4.onrender.com/'
const app = 'https://appetize.io/app/b_v44ywc54qujrzjtsppwxo4riva'
const copied = ref(false)
async function copyUrl() {
  try {
    await navigator.clipboard.writeText(active.value)
    copied.value = true
    setTimeout(() => copied.value = false, 2000)
  } catch {
    window.prompt('Sao chép URL vào cài đặt Android', active.value)
  }
}
function openApp() {
  window.open(app, '_blank', 'popup,width=490,height=850,resizable=yes,noopener')
}
</script>

<template>
  <div class="demo" @click.stop @keydown.stop>
      <div class="bar">
        <a :href="active" target="_blank" rel="noopener noreferrer">{{ active }}</a>
        <button @click="copyUrl">{{ copied ? 'Đã sao chép' : 'Sao chép URL' }}</button>
        <button @click="openApp">Mở Android ↗</button>
      </div>
      <div class="panel">
        <iframe v-if="visible" :src="active" title="Mock server và HTTP log" referrerpolicy="no-referrer"
          sandbox="allow-scripts allow-same-origin allow-modals" />
      </div>
      <small>Dán URL vào Cài đặt trong app → Kiểm tra kết nối → Lưu &amp; Đồng bộ</small>
  </div>
</template>

<style scoped>
.demo { font: 16px/1.4 Arial, sans-serif; }
.bar { display: flex; gap: 12px; align-items: center; margin: 8px 0; }
button { background: var(--green); color: white; padding: 7px 14px; border-radius: 6px; }
a { flex: 1; color: var(--ink); user-select: text; }
.panel { height: 286px; overflow: hidden; border: 1px solid var(--rule); border-radius: 10px; }
iframe { width: 133.333%; max-width: none; height: 133.333%; transform: scale(.75); transform-origin: 0 0; border: 0; }
small { display: block; margin-top: 8px; font-size: 15px; }
</style>

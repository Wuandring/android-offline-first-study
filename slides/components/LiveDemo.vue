<script setup lang="ts">
import { useIsSlideActive } from '@slidev/client'

const visible = useIsSlideActive()
const server = 'https://offline-first-nhom4.onrender.com/'
</script>

<template>
  <div @click.stop @keydown.stop>
    <div class="panel">
      <iframe v-if="visible" :src="server" title="Mock server và HTTP log"
        referrerpolicy="no-referrer" sandbox="allow-scripts allow-same-origin allow-modals" />
    </div>
    <a :href="server" target="_blank" rel="noopener noreferrer">Mở dashboard Render trong tab riêng ↗</a>
  </div>
</template>

<style scoped>
.panel { height: 334px; overflow: hidden; border: 1px solid var(--rule); border-radius: 10px; }
iframe { width: 133.333%; max-width: none; height: 133.333%; transform: scale(.75); transform-origin: 0 0; border: 0; }
a { display: inline-block; margin-top: 8px; font: 16px Arial, sans-serif; color: var(--green); }
</style>

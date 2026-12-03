<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import { ElButton } from 'element-plus'
import { getSystemInfo } from '../api/system'

const state = ref<'loading' | 'connected' | 'unavailable'>('loading')
let controller: AbortController | undefined
let timeout: ReturnType<typeof setTimeout> | undefined

async function check() {
  controller?.abort()
  if (timeout) clearTimeout(timeout)
  const current = new AbortController()
  controller = current
  state.value = 'loading'
  const currentTimeout = setTimeout(() => current.abort(), 5000)
  timeout = currentTimeout
  try {
    await getSystemInfo(current.signal)
    if (controller === current) state.value = 'connected'
  } catch {
    if (controller === current) state.value = 'unavailable'
  } finally {
    clearTimeout(currentTimeout)
  }
}

onMounted(check)
onUnmounted(() => {
  controller?.abort()
  clearTimeout(timeout)
})
</script>

<template>
  <div class="service-status" aria-live="polite">
    <span :class="['status-dot', state]" aria-hidden="true"></span>
    <span>{{ state === 'loading' ? '正在连接服务' : state === 'connected' ? '服务已连接' : '暂时无法连接服务' }}</span>
    <ElButton v-if="state === 'unavailable'" link @click="check">重试</ElButton>
  </div>
</template>

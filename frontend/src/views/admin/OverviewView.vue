<script setup lang="ts">
import { ElAlert } from 'element-plus'
import { onMounted, ref } from 'vue'
import { request, errorMessage } from '../../api/http'
import type { Dashboard, Dealer } from '../../types/api'
/** 本店概览数据，口径由服务端统一计算。 */
const dashboard = ref<Dashboard>()
/** 当前门店资料；管理端由服务端限定所属门店。 */
const dealer = ref<Dealer>()
/** 展示给用户的失败提示，包含必要请求号。 */
const error = ref('')
/** 读取当前页面的真实API数据并展示加载失败，不填充伪造结果。 */
async function load() {
  error.value = ''
  try {
    ;[dashboard.value, dealer.value] = await Promise.all([
      request<Dashboard>('/admin/dashboard'),
      request<Dealer>('/admin/dealer'),
    ])
  } catch (e) {
    error.value = errorMessage(e)
  }
}
onMounted(load)
</script>

<template>
  <p class="eyebrow">DEALER WORKSPACE</p>
  <h1 class="admin-title">{{ dealer?.name ?? '门店工作台' }}</h1>
  <ElAlert v-if="error" :title="error" type="error" :closable="false" />
  <div v-if="dashboard" class="metric-grid">
    <article class="panel">
      <span>今日计划预约总数</span><strong>{{ dashboard.total }}</strong>
    </article>
    <article class="panel">
      <span>未来待处理</span><strong>{{ dashboard.pending }}</strong>
    </article>
    <article class="panel">
      <span>今日已完成</span><strong>{{ dashboard.completed }}</strong>
    </article>
    <article class="panel">
      <span>今日未到店</span><strong>{{ dashboard.noShow }}</strong>
    </article>
  </div>
  <section class="admin-panel">
    <h2>今天，从一次顺畅的试驾开始</h2>
    <p>及时处理待确认预约，维护可约时段，让每一次到店都有准备。</p>
    <div class="actions">
      <RouterLink class="primary-link" to="/admin/reservations">处理预约 →</RouterLink
      ><RouterLink to="/admin/resources">管理门店与时段 →</RouterLink
      ><button @click="load">刷新概览</button>
    </div>
  </section>
</template>

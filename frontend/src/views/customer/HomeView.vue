<script setup lang="ts">
import { ElAlert } from 'element-plus'
import { onMounted, ref } from 'vue'
import { request, errorMessage } from '../../api/http'
import type { Dealer } from '../../types/api'
/** 当前城市筛选得到的真实门店列表。 */
const dealers = ref<Dealer[]>([])
/** 门店城市筛选条件；空值表示全部城市。 */
const city = ref('')
/** 查询进行状态，用于展示加载反馈。 */
const loading = ref(false)
/** 展示给用户的失败提示，包含必要请求号。 */
const error = ref('')
/** 读取当前页面的真实API数据并展示加载失败，不填充伪造结果。 */
async function load() {
  loading.value = true
  error.value = ''
  try {
    dealers.value = await request<Dealer[]>(
      '/dealers' + (city.value ? '?city=' + encodeURIComponent(city.value) : ''),
    )
  } catch (e) {
    error.value = errorMessage(e)
  } finally {
    loading.value = false
  }
}
onMounted(load)
</script>

<template>
  <section class="hero">
    <p class="eyebrow">YOUR NEXT DRIVE</p>
    <h1>下一段旅程，<br />从一次试驾开始。</h1>
    <p class="lead">找到心仪的车型，选择合适的时间，与门店约定下一次出发。</p>
    <a class="primary-link" href="#dealers">探索门店与车型 →</a>
  </section>
  <section class="steps" aria-label="预约流程预览">
    <article>
      <span>01</span>
      <h2>选择门店与车型</h2>
      <p>了解门店与车型，找到适合自己的试驾体验。</p>
    </article>
    <article>
      <span>02</span>
      <h2>预约合适的时间</h2>
      <p>查看可约时段，提交联系方式与试驾意向。</p>
    </article>
    <article>
      <span>03</span>
      <h2>确认后到店体验</h2>
      <p>门店确认后按约到店，开启你的驾驶体验。</p>
    </article>
  </section>
  <section id="dealers" class="page-section">
    <div class="section-heading">
      <div>
        <p class="eyebrow">FIND YOUR DEALER</p>
        <h2>选择你的试驾门店</h2>
      </div>
      <label
        >城市
        <select v-model="city" @change="load">
          <option value="">全部城市</option>
          <option>南京</option>
          <option>上海</option>
        </select></label
      >
    </div>
    <ElAlert v-if="error" :title="error" type="error" :closable="false" />
    <p v-if="loading" role="status">正在查找门店…</p>
    <p v-else-if="!dealers.length && !error">当前城市暂无可约门店。</p>
    <div class="dealer-grid">
      <article v-for="dealer in dealers" :key="dealer.id" class="panel">
        <p class="eyebrow">{{ dealer.city }}</p>
        <h2>{{ dealer.name }}</h2>
        <p>{{ dealer.address }}</p>
        <p>营业 {{ dealer.businessOpen.slice(0, 5) }}—{{ dealer.businessClose.slice(0, 5) }}</p>
        <RouterLink class="primary-link" :to="'/dealers/' + dealer.id">查看车型与时段 →</RouterLink>
      </article>
    </div>
    <button v-if="error" class="secondary-button" @click="load">重新加载</button>
  </section>
</template>

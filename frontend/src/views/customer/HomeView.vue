<script setup lang="ts">
import { ElButton } from 'element-plus'
import ServiceStatus from '../../components/ServiceStatus.vue'
</script>

<template>
  <section class="hero">
    <p class="eyebrow">YOUR NEXT DRIVE</p>
    <h1>下一段旅程，<br />从一次试驾开始。</h1>
    <p class="lead">找到心仪的车型，选择合适的时间，与门店约定下一次出发。</p>
    <ElButton type="primary" size="large" disabled>门店预约即将开放</ElButton>
    <ServiceStatus />
  </section>
  <section class="steps" aria-label="预约流程预览">
    <article><span>01</span><h2>选择门店与车型</h2><p>了解门店与车型，找到适合自己的试驾体验。</p></article>
    <article><span>02</span><h2>预约合适的时间</h2><p>查看可约时段，提交联系方式与试驾意向。</p></article>
    <article><span>03</span><h2>确认后到店体验</h2><p>门店确认后按约到店，开启你的驾驶体验。</p></article>
  </section>
</template>

<script setup lang="ts">
import { ElAlert } from 'element-plus'
import ServiceStatus from '../../components/ServiceStatus.vue'
</script>

<template>
  <p class="eyebrow">DEALER WORKSPACE</p>
  <h1 class="admin-title">门店工作台</h1>
  <ElAlert title="当前为工程骨架，业务功能尚未开放" type="info" :closable="false" />
  <section class="admin-panel">
    <h2>预约管理，即将就绪</h2>
    <p>后续将在这里处理预约、维护试驾时段，并查看本店运营概览。</p>
    <p>当前页面不展示客户信息，也不提供管理操作。</p>
    <ServiceStatus />
  </section>
</template>

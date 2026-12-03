<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElAlert, ElButton } from 'element-plus'
import { request, errorMessage } from '../../api/http'
import { statuses, dateText } from '../../types/api'
import type { Reservation } from '../../types/api'
/** 客户/管理端共用页面的展示模式，不作为权限凭证。 */
const props = defineProps<{ admin?: boolean }>()
/** 当前页面路由，用于读取资源标识及登录回跳参数。 */
const route = useRoute()
/** 已授权预约详情快照，动作结果以服务端响应更新。 */
const reservation = ref<Reservation>()
/** 展示给用户的失败提示，包含必要请求号。 */
const error = ref('')
/** 门店拒绝时填写的原因，不能为空。 */
const reason = ref('')
/** 写请求进行状态，用于避免重复点击。 */
const busy = ref(false)
/** 根据页面模式构造当前预约端点，服务端仍校验角色与归属。 */
const path = () => `${props.admin ? '/admin' : ''}/reservations/${String(route.params.id)}`
/** 读取当前页面的真实API数据并展示加载失败，不填充伪造结果。 */
async function load() {
  try {
    reservation.value = await request<Reservation>(path())
  } catch (e) {
    error.value = errorMessage(e)
  }
}
/** 提交预约动作；失败后刷新真实状态，避免显示已经失效的本地快照。 */
async function act(action: string) {
  busy.value = true
  error.value = ''
  try {
    reservation.value = await request<Reservation>(path() + '/' + action, {
      method: 'POST',
      body: action === 'reject' ? { reason: reason.value } : undefined,
    })
  } catch (e) {
    const message = errorMessage(e)
    await load()
    error.value = message
  } finally {
    busy.value = false
  }
}
onMounted(load)
</script>
<template>
  <section :class="admin ? '' : 'page-section'">
    <RouterLink :to="admin ? '/admin/reservations' : '/reservations'">← 返回预约列表</RouterLink>
    <h1 class="page-title">预约详情</h1>
    <ElAlert v-if="error" :title="error" type="error" :closable="false" />
    <template v-if="reservation"
      ><div class="panel">
        <span class="status-pill">{{ statuses[reservation.status] }}</span>
        <h2>{{ reservation.dealerName }} · {{ reservation.modelName }}</h2>
        <p>试驾时间：{{ dateText(reservation.startAt) }}—{{ dateText(reservation.endAt) }}</p>
        <p>地址：{{ reservation.dealerAddress }}</p>
        <p>联系人：{{ reservation.contactName }} · {{ reservation.contactPhone }}</p>
        <p v-if="reservation.note">备注：{{ reservation.note }}</p>
        <p class="muted">预约编号：{{ reservation.reservationNo }}</p>
        <p v-if="reservation.status === 'PENDING'" class="notice">
          预约已提交，请等待门店确认；到开始时间仍未确认将自动过期。
        </p>
        <div class="actions" v-if="!admin && ['PENDING', 'CONFIRMED'].includes(reservation.status)">
          <ElButton :disabled="busy" @click="act('cancel')">取消预约</ElButton>
        </div>
        <div v-if="admin && reservation.status === 'PENDING'" class="actions">
          <ElButton type="primary" :disabled="busy" @click="act('confirm')">确认预约</ElButton>
          <label
            >拒绝原因<input
              v-model="reason"
              maxlength="200"
              placeholder="拒绝时必填"
              :disabled="busy"
          /></label>
          <ElButton type="danger" :disabled="busy || !reason.trim()" @click="act('reject')"
            >拒绝预约</ElButton
          >
        </div>
        <div v-if="admin && reservation.status === 'CONFIRMED'" class="actions">
          <ElButton type="primary" :disabled="busy" @click="act('complete')">完成试驾</ElButton
          ><ElButton :disabled="busy" @click="act('no-show')">标记未到店</ElButton
          ><span class="muted">开始后可完成；结束15分钟后可标记未到店。</span>
        </div>
      </div>
      <div class="panel">
        <h2>预约动态</h2>
        <ol class="history">
          <li v-for="(h, i) in reservation.history" :key="i">
            <strong>{{ statuses[h.toStatus] }}</strong
            ><span>{{ dateText(h.createdAt) }}</span>
            <p>{{ h.reason || (h.actorRole === 'STORE_ADMIN' ? '门店处理' : '客户操作') }}</p>
          </li>
        </ol>
      </div></template
    >
    <p v-else-if="!error" role="status">正在加载预约…</p>
  </section>
</template>

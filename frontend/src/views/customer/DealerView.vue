<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElAlert, ElButton } from 'element-plus'
import { request, errorMessage, ApiError } from '../../api/http'
import { account, draftKey } from '../../composables/auth'
import { localDate, dateText } from '../../types/api'
import type { Dealer, Model, Slot, Reservation } from '../../types/api'
/** 当前页面路由，用于读取资源标识及登录回跳参数。 */
const route = useRoute()
/** 应用路由与导航器；页面守卫只改善交互，权限仍由服务端判断。 */
const router = useRouter()
/** 当前门店资料；管理端由服务端限定所属门店。 */
const dealer = ref<Dealer>()
/** 当前门店可选车型及本店开放状态。 */
const models = ref<Model[]>([])
/** 当前日期/车型的时段快照，提交仍以服务端复核为准。 */
const slots = ref<Slot[]>([])
/** 当前选择的全局车型ID。 */
const modelId = ref('')
/** 当前选择的Shanghai本地日期。 */
const date = ref(typeof route.query.date === 'string' ? route.query.date : localDate())
/** 已选可约时段；切换查询条件后清空，避免误提交旧资源。 */
const selected = ref<Slot>()
/** 查询进行状态，用于展示加载反馈。 */
const loading = ref(false)
/** 写请求进行状态，用于避免重复点击。 */
const busy = ref(false)
/** 展示给用户的失败提示，包含必要请求号。 */
const error = ref('')
/** 客户填写的联系人，提交时由前后端校验。 */
const name = ref('')
/** 客户填写的联系手机号，仅用于联系。 */
const phone = ref('')
/** 客户可选备注，最多200字符。 */
const note = ref('')
/** 是否已阅读当前版本试驾须知。 */
const accepted = ref(false)
/** 当前创建意图的UUID；响应不确定时保留原号重试。 */
let requestKey = ''
/** 上次规范化提交参数；参数变化后生成新请求号。 */
let lastPayload = ''
/** 时段查询序号，用于丢弃较旧请求的迟到响应。 */
let slotGeneration = 0
/** 仅保存当前客户的必要预约上下文，支持会话失效后继续提交。 */
function saveDraft(payload: string) {
  if (!account.value) {
    return
  }
  sessionStorage.setItem(
    draftKey,
    JSON.stringify({
      owner: account.value.id,
      dealerId: route.params.id,
      slotId: selected.value?.id,
      modelId: modelId.value,
      date: date.value,
      name: name.value,
      phone: phone.value,
      note: note.value,
      accepted: accepted.value,
      requestKey,
      payload,
    }),
  )
}
/** 登录回跳只携带门店、车型、日期和时段，不把联系信息写入URL。 */
function bookingReturnPath() {
  return router.resolve({
    path: route.path,
    query: { date: date.value, model: modelId.value, slot: selected.value?.id },
  }).fullPath
}
/** 重新读取所选日期时段；仅最新请求生效，可按同账户草稿恢复选择。 */
async function loadSlots(restore = false) {
  if (!modelId.value) {
    return
  }
  const generation = ++slotGeneration
  loading.value = true
  error.value = ''
  selected.value = undefined
  slots.value = []
  try {
    const result = await request<Slot[]>(
      `/dealers/${String(route.params.id)}/slots?modelId=${encodeURIComponent(modelId.value)}&date=${date.value}`,
    )
    if (generation !== slotGeneration) {
      return
    }
    slots.value = result
    if (restore && typeof route.query.slot === 'string') {
      selected.value = result.find((s) => s.id === route.query.slot && s.bookable)
    }
    if (restore && account.value) {
      const raw = sessionStorage.getItem(draftKey)
      if (raw) {
        const d = JSON.parse(raw) as {
          owner: string
          dealerId: string
          slotId: string
          name: string
          phone: string
          note: string
          accepted: boolean
          requestKey: string
          payload: string
        }
        if (d.owner === account.value.id && d.dealerId === route.params.id) {
          selected.value = slots.value.find((s) => s.id === d.slotId && s.bookable)
          name.value = d.name
          phone.value = d.phone
          note.value = d.note
          accepted.value = d.accepted
          requestKey = d.requestKey
          lastPayload = d.payload
        }
      }
    }
  } catch (e) {
    if (generation === slotGeneration) {
      error.value = errorMessage(e)
    }
  } finally {
    if (generation === slotGeneration) {
      loading.value = false
    }
  }
}
/** 加载门店及车型，再恢复当前账户上下文并查询可约时段。 */
async function initialize() {
  error.value = ''
  try {
    const [store, vehicles] = await Promise.all([
      request<Dealer>(`/dealers/${String(route.params.id)}`),
      request<Model[]>(`/dealers/${String(route.params.id)}/models`),
    ])
    dealer.value = store
    models.value = vehicles
    modelId.value = vehicles.find((m) => m.id === route.query.model)?.id ?? vehicles[0]?.id ?? ''
    const raw = sessionStorage.getItem(draftKey)
    if (raw && account.value) {
      try {
        const d = JSON.parse(raw) as {
          owner: string
          dealerId: string
          modelId: string
          date: string
        }
        if (d.owner === account.value.id && d.dealerId === route.params.id) {
          modelId.value = d.modelId
          date.value = d.date
        }
      } catch {
        sessionStorage.removeItem(draftKey)
      }
    }
    await loadSlots(true)
  } catch (e) {
    error.value = errorMessage(e)
  }
}
watch(() => route.params.id, initialize)
onMounted(initialize)
/** 校验并提交当前表单，保留失败输入；业务结果仍由服务端裁定。 */
async function submit() {
  if (!selected.value || !account.value) {
    return
  }
  busy.value = true
  error.value = ''
  const body = {
    slotId: selected.value.id,
    contactName: name.value.trim(),
    contactPhone: phone.value.trim(),
    note: note.value.trim(),
    noticeVersion: 'v1',
    noticeAccepted: accepted.value,
  }
  const payload = JSON.stringify(body)
  if (!requestKey || payload !== lastPayload) {
    requestKey = crypto.randomUUID()
    lastPayload = payload
  }
  saveDraft(payload)
  try {
    const reservation = await request<Reservation>('/reservations', {
      method: 'POST',
      body,
      key: requestKey,
    })
    sessionStorage.removeItem(draftKey)
    await router.push('/reservations/' + reservation.id)
  } catch (e) {
    error.value = errorMessage(e)
    if (e instanceof ApiError && e.status === 401) {
      await router.push({ path: '/login', query: { next: route.fullPath } })
    } else if (
      e instanceof ApiError &&
      ['SLOT_FULL', 'SLOT_UNAVAILABLE', 'BOOKING_WINDOW_CLOSED'].includes(e.code)
    ) {
      const message = error.value
      await loadSlots()
      error.value = message
    }
  } finally {
    busy.value = false
  }
}
</script>
<template>
  <section class="page-section">
    <RouterLink to="/">← 返回门店列表</RouterLink>
    <h1 class="page-title">{{ dealer?.name ?? '门店详情' }}</h1>
    <p>{{ dealer?.address }} · {{ dealer?.phone }}</p>
    <ElAlert v-if="error" :title="error" type="error" :closable="false" />
    <div class="booking-grid">
      <div class="panel">
        <h2>选择车型与时间</h2>
        <label
          >试驾车型<select v-model="modelId" :disabled="busy" @change="loadSlots()">
            <option v-for="m in models" :key="m.id" :value="m.id">
              {{ m.name }} · {{ m.description }}
            </option>
          </select></label
        >
        <label
          >试驾日期<input
            v-model="date"
            type="date"
            :min="localDate()"
            :max="localDate(13)"
            :disabled="busy"
            @change="loadSlots()"
        /></label>
        <p v-if="loading" role="status">正在查询可约时段…</p>
        <p v-else-if="!slots.length">当天暂无时段，请尝试其他日期或车型。</p>
        <div class="slot-grid">
          <button
            v-for="s in slots"
            :key="s.id"
            :class="['slot-button', { selected: selected?.id === s.id }]"
            :disabled="!s.bookable || busy"
            @click="selected = s"
          >
            <strong
              >{{ dateText(s.startAt).split(' ')[1] }}—{{ dateText(s.endAt).split(' ')[1] }}</strong
            >
            <span>{{ s.bookable ? `剩余 ${s.remaining} 个名额` : s.unavailableReason }}</span>
          </button>
        </div>
      </div>
      <div class="panel">
        <h2>确认预约</h2>
        <p v-if="!selected" class="muted">先选择一个可约时段。</p>
        <template v-else
          ><p>{{ selected.modelName }} · {{ dateText(selected.startAt) }}</p>
          <RouterLink
            v-if="!account"
            class="primary-link"
            :to="{ path: '/login', query: { next: bookingReturnPath() } }"
            >登录后预约</RouterLink
          >
          <ElAlert
            v-else-if="account.role !== 'CUSTOMER'"
            title="请使用客户账户提交预约"
            type="info"
            :closable="false"
          />
          <form v-else @submit.prevent="submit">
            <label
              >联系人<input
                v-model="name"
                required
                maxlength="30"
                autocomplete="name"
                :disabled="busy"
            /></label>
            <label
              >手机号<input
                v-model="phone"
                required
                type="tel"
                pattern="1[0-9]{10}"
                maxlength="11"
                autocomplete="tel"
                :disabled="busy"
            /></label>
            <label>备注<textarea v-model="note" maxlength="200" :disabled="busy" /></label>
            <p class="notice">
              试驾须知：预约需门店确认；请携带有效驾照到店，由门店线下核验试驾资格。手机号仅作联系用途，本演示不发送短信或验证其归属。
            </p>
            <label class="checkbox-label"
              ><input
                v-model="accepted"
                type="checkbox"
                required
                :disabled="busy"
              />我已阅读并同意试驾须知</label
            >
            <ElButton type="primary" native-type="submit" :loading="busy">提交预约</ElButton>
          </form>
        </template>
      </div>
    </div>
  </section>
</template>

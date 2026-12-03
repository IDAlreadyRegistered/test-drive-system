<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElAlert, ElButton } from 'element-plus'
import { request, errorMessage } from '../../api/http'
import { localDate, dateText } from '../../types/api'
import type { Dealer, Model, Slot } from '../../types/api'
/** 当前门店资料；管理端由服务端限定所属门店。 */
const dealer = ref<Dealer>()
/** 当前门店可选车型及本店开放状态。 */
const models = ref<Model[]>([])
/** 当前日期/车型的时段快照，提交仍以服务端复核为准。 */
const slots = ref<Slot[]>([])
/** 当前选择的Shanghai本地日期。 */
const date = ref(localDate())
/** 当前选择的全局车型ID。 */
const modelId = ref('')
/** 新排班的本地整点开始时间。 */
const hour = ref('10:00')
/** 新时段容量，范围1至20。 */
const capacity = ref(2)
/** 写请求进行状态，用于避免重复点击。 */
const busy = ref(false)
/** 展示给用户的失败提示，包含必要请求号。 */
const error = ref('')
/** 当前操作成功反馈。 */
const message = ref('')
/** 重新读取所选日期时段；仅最新请求生效，可按同账户草稿恢复选择。 */
async function loadSlots() {
  slots.value = await request<Slot[]>('/admin/slots?date=' + date.value)
}
/** 读取当前页面的真实API数据并展示加载失败，不填充伪造结果。 */
async function load() {
  error.value = ''
  try {
    ;[dealer.value, models.value] = await Promise.all([
      request<Dealer>('/admin/dealer'),
      request<Model[]>('/admin/models'),
    ])
    modelId.value ||= models.value[0]?.id ?? ''
    await loadSlots()
  } catch (e) {
    error.value = errorMessage(e)
  }
}
/** 统一管理资源写入状态与成功反馈，操作后重新查询真实资源。 */
async function execute(work: () => Promise<unknown>, success: string) {
  busy.value = true
  error.value = ''
  message.value = ''
  try {
    await work()
    message.value = success
    await load()
  } catch (e) {
    error.value = errorMessage(e)
  } finally {
    busy.value = false
  }
}
/** 切换排班日期后重新读取时段，失败时显示可读提示。 */
async function changeDate() {
  try {
    await loadSlots()
  } catch (e) {
    error.value = errorMessage(e)
  }
}
/** 提交本店可编辑资料，不从页面指定其他所属门店。 */
async function saveDealer() {
  if (dealer.value) {
    await execute(
      () => request('/admin/dealer', { method: 'PUT', body: dealer.value }),
      '门店资料已保存，已发布时段不受营业时间修改影响',
    )
  }
}
/** 切换本店车型开放状态，不撤销已接受预约。 */
async function toggleModel(model: Model) {
  await execute(
    () =>
      request('/admin/models/' + model.id, { method: 'PUT', body: { enabled: !model.enabled } }),
    '车型状态已更新，已有预约不受影响',
  )
}
/** 把Shanghai本地日期/时刻转换为UTC，创建一小时排班。 */
async function createSlot() {
  await execute(
    () =>
      request('/admin/slots', {
        method: 'POST',
        body: {
          modelId: modelId.value,
          startAt: new Date(date.value + 'T' + hour.value + ':00+08:00').toISOString(),
          capacity: capacity.value,
        },
      }),
    '时段已创建',
  )
}
/** 仅提交容量及开放标记，保留时段资源和时间。 */
async function saveSlot(slot: Slot, open = slot.open) {
  await execute(
    () =>
      request('/admin/slots/' + slot.id, {
        method: 'PATCH',
        body: { capacity: slot.capacity, open },
      }),
    '时段已更新',
  )
}
onMounted(load)
</script>
<template>
  <h1 class="page-title">门店与时段</h1>
  <ElAlert v-if="error" :title="error" type="error" :closable="false" /><ElAlert
    v-if="message"
    :title="message"
    type="success"
    :closable="false"
  />
  <div v-if="dealer" class="panel">
    <h2>{{ dealer.name }} · 门店资料</h2>
    <form class="resource-form" @submit.prevent="saveDealer">
      <label>门店名称<input v-model="dealer.name" required maxlength="100" /></label
      ><label>地址<input v-model="dealer.address" required maxlength="200" /></label
      ><label>联系电话<input v-model="dealer.phone" required maxlength="30" /></label
      ><label>开始营业<input v-model="dealer.businessOpen" type="time" required /></label
      ><label>结束营业<input v-model="dealer.businessClose" type="time" required /></label
      ><ElButton type="primary" native-type="submit" :loading="busy">保存门店资料</ElButton>
    </form>
  </div>
  <div class="panel">
    <h2>可约车型</h2>
    <div v-for="model in models" :key="model.id" class="model-row">
      <div>
        <strong>{{ model.name }}</strong>
        <p>{{ model.description }}</p>
      </div>
      <ElButton :disabled="busy" @click="toggleModel(model)">{{
        model.enabled ? '下架' : '上架'
      }}</ElButton>
    </div>
  </div>
  <div class="panel">
    <h2>时段排班</h2>
    <form class="resource-form" @submit.prevent="createSlot">
      <label>日期<input v-model="date" type="date" required @change="changeDate" /></label
      ><label
        >车型<select v-model="modelId">
          <option v-for="m in models" :key="m.id" :value="m.id">{{ m.name }}</option>
        </select></label
      ><label>开始时间<input v-model="hour" type="time" step="3600" required /></label
      ><label>名额<input v-model.number="capacity" type="number" min="1" max="20" required /></label
      ><ElButton native-type="submit" type="primary" :loading="busy">创建一小时时段</ElButton>
    </form>
    <p class="muted">关闭或下架仅阻止新预约，不取消已有预约。容量不能低于已分配名额。</p>
    <div class="table-scroll">
      <table>
        <thead>
          <tr>
            <th>车型</th>
            <th>时间</th>
            <th>已分配</th>
            <th>容量</th>
            <th>状态 / 操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="s in slots" :key="s.id">
            <td>{{ s.modelName }}</td>
            <td>{{ dateText(s.startAt) }}</td>
            <td>{{ s.allocatedCount }}</td>
            <td>
              <input
                :aria-label="s.modelName + '容量'"
                v-model.number="s.capacity"
                type="number"
                min="1"
                max="20"
                class="capacity-input"
              />
            </td>
            <td>
              <div class="actions">
                <button :disabled="busy" @click="saveSlot(s)">保存容量</button
                ><button :disabled="busy" @click="saveSlot(s, !s.open)">
                  {{ s.open ? '关闭时段' : '开放时段' }}
                </button>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
      <p v-if="!slots.length">当天暂无排班。</p>
    </div>
  </div>
</template>

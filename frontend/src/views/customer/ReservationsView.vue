<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElAlert } from 'element-plus'
import { request, errorMessage } from '../../api/http'
import { statuses, dateText } from '../../types/api'
import type { Page, Reservation } from '../../types/api'
/** 客户/管理端共用页面的展示模式，不作为权限凭证。 */
const props = defineProps<{ admin?: boolean }>()
/** 当前有界预约页及服务端总数；列表号码已由后端脱敏。 */
const data = ref<Page<Reservation>>({ items: [], page: 1, size: 20, total: 0 })
/** 预约状态筛选，空值表示全部状态。 */
const status = ref('')
/** 当前选择的Shanghai本地日期。 */
const date = ref('')
/** 从1开始的当前页码。 */
const page = ref(1)
/** 查询进行状态，用于展示加载反馈。 */
const loading = ref(false)
/** 展示给用户的失败提示，包含必要请求号。 */
const error = ref('')
/** 列表查询序号，避免快速筛选时旧响应覆盖新结果。 */
let generation = 0
/** 读取当前页面的真实API数据并展示加载失败，不填充伪造结果。 */
async function load(reset = false) {
  if (reset) {
    page.value = 1
  }
  loading.value = true
  error.value = ''
  const current = ++generation
  try {
    const result = await request<Page<Reservation>>(
      `${props.admin ? '/admin' : ''}/reservations?page=${page.value}&size=20&status=${status.value}${props.admin && date.value ? '&date=' + date.value : ''}`,
    )
    if (current === generation) {
      data.value = result
    }
  } catch (e) {
    if (current === generation) {
      error.value = errorMessage(e)
    }
  } finally {
    if (current === generation) {
      loading.value = false
    }
  }
}
/** 切换预约页码后重新读取服务端数据。 */
async function move(delta: number) {
  page.value += delta
  await load()
}
onMounted(() => load())
</script>
<template>
  <section :class="admin ? '' : 'page-section'">
    <h1 class="page-title">{{ admin ? '预约管理' : '我的预约' }}</h1>
    <div class="filters">
      <label
        >状态<select v-model="status" @change="load(true)">
          <option value="">全部状态</option>
          <option v-for="(label, key) in statuses" :key="key" :value="key">{{ label }}</option>
        </select></label
      >
      <label v-if="admin">试驾日期<input v-model="date" type="date" @change="load(true)" /></label
      ><button @click="load()">刷新</button>
    </div>
    <ElAlert v-if="error" :title="error" type="error" :closable="false" />
    <p v-if="loading" role="status">正在加载预约…</p>
    <p v-else-if="!data.items.length" class="panel">
      暂无符合条件的预约。<RouterLink v-if="!admin" to="/">去看看门店 →</RouterLink>
    </p>
    <div v-else class="table-scroll panel">
      <table>
        <thead>
          <tr>
            <th>门店 / 车型</th>
            <th>试驾时间</th>
            <th>联系人</th>
            <th>状态</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="r in data.items" :key="r.id">
            <td>
              {{ r.dealerName }}<br /><strong>{{ r.modelName }}</strong>
            </td>
            <td>{{ dateText(r.startAt) }}</td>
            <td>{{ r.contactName }}<br />{{ r.contactPhone }}</td>
            <td>
              <span class="status-pill">{{ statuses[r.status] }}</span>
            </td>
            <td>
              <RouterLink :to="(admin ? '/admin' : '') + '/reservations/' + r.id"
                >查看详情</RouterLink
              >
            </td>
          </tr>
        </tbody>
      </table>
    </div>
    <div class="pagination">
      <button :disabled="page <= 1 || loading" @click="move(-1)">上一页</button
      ><span>第 {{ page }} 页 · 共 {{ data.total }} 条</span
      ><button :disabled="page * 20 >= data.total || loading" @click="move(1)">下一页</button>
    </div>
  </section>
</template>

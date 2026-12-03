<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElAlert, ElButton } from 'element-plus'
import { request, errorMessage } from '../../api/http'
import { setAccount } from '../../composables/auth'
import type { Account } from '../../types/api'
/** 当前页面路由，用于读取资源标识及登录回跳参数。 */
const route = useRoute()
/** 应用路由与导航器；页面守卫只改善交互，权限仍由服务端判断。 */
const router = useRouter()
/** 当前是否为注册页面；与登录共用输入布局。 */
const registering = computed(() => route.path === '/register')
/** 登录或注册账户名，不作为业务授权来源。 */
const username = ref('')
/** 仅本表单内的密码输入，成功或切换页面后清空。 */
const password = ref('')
/** 写请求进行状态，用于避免重复点击。 */
const busy = ref(false)
/** 展示给用户的失败提示，包含必要请求号。 */
const error = ref('')
/** 当前操作成功反馈。 */
const message = ref('')
watch(
  () => route.path,
  () => {
    password.value = ''
    error.value = ''
    message.value = ''
  },
)
/** 校验并提交当前表单，保留失败输入；业务结果仍由服务端裁定。 */
async function submit() {
  busy.value = true
  error.value = ''
  message.value = ''
  try {
    if (registering.value) {
      await request<Account>('/auth/register', {
        method: 'POST',
        body: { username: username.value, password: password.value },
      })
      password.value = ''
      await router.push({ path: '/login', query: route.query })
      message.value = '注册成功，请登录'
    } else {
      const user = await request<Account>('/auth/login', {
        method: 'POST',
        form: new URLSearchParams({ username: username.value, password: password.value }),
      })
      setAccount(user)
      password.value = ''
      let next = user.role === 'STORE_ADMIN' ? '/admin' : '/'
      const requestedNext = route.query.next
      if (
        typeof requestedNext === 'string' &&
        requestedNext.startsWith('/') &&
        !requestedNext.startsWith('//')
      ) {
        next = requestedNext
      }
      await router.push(next)
    }
  } catch (e) {
    error.value = errorMessage(e)
  } finally {
    busy.value = false
  }
}
</script>
<template>
  <section class="auth-panel panel">
    <p class="eyebrow">WELCOME TO TEST DRIVE</p>
    <h1 class="page-title">{{ registering ? '创建客户账户' : '欢迎回来' }}</h1>
    <p>
      {{ registering ? '注册后即可预约心仪的试驾体验。' : '客户与门店管理员使用同一登录入口。' }}
    </p>
    <ElAlert v-if="error" :title="error" type="error" :closable="false" />
    <ElAlert v-if="message" :title="message" type="success" :closable="false" />
    <form @submit.prevent="submit">
      <label
        >用户名<input
          v-model="username"
          required
          autocomplete="username"
          minlength="3"
          maxlength="40"
          pattern="[A-Za-z0-9_-]+"
      /></label>
      <label
        >密码<input
          v-model="password"
          type="password"
          required
          :autocomplete="registering ? 'new-password' : 'current-password'"
          :minlength="registering ? 12 : undefined"
          maxlength="72"
      /></label>
      <p v-if="registering" class="muted">密码至少12字符，UTF-8编码不超过72字节。</p>
      <ElButton type="primary" native-type="submit" :loading="busy" size="large">{{
        registering ? '注册' : '登录'
      }}</ElButton>
    </form>
    <RouterLink :to="{ path: registering ? '/login' : '/register', query: route.query }">{{
      registering ? '已有账户，前往登录' : '还没有账户？注册客户账户'
    }}</RouterLink>
  </section>
</template>

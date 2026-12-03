<script setup lang="ts">
import { useRouter } from 'vue-router'
import { account, logout } from '../composables/auth'
import { errorMessage } from '../api/http'
import { ElMessage } from 'element-plus'
/** 应用路由与导航器；页面守卫只改善交互，权限仍由服务端判断。 */
const router = useRouter()
/** 退出登录并导航到公开页面，失败时保留明确反馈。 */
async function leave() {
  try {
    await logout()
    await router.push('/')
  } catch (e) {
    ElMessage.error(errorMessage(e))
  }
}
</script>
<template>
  <header class="site-header">
    <RouterLink class="brand" to="/">TEST DRIVE<span>预约试驾</span></RouterLink>
    <nav aria-label="主导航">
      <RouterLink to="/">门店与车型</RouterLink>
      <RouterLink v-if="account?.role === 'CUSTOMER'" to="/reservations">我的预约</RouterLink>
      <RouterLink v-if="account?.role === 'STORE_ADMIN'" to="/admin">门店管理</RouterLink>
      <RouterLink v-if="!account" to="/login">登录</RouterLink>
      <template v-else
        ><span>{{ account.username }}</span
        ><button class="link-button" @click="leave">退出</button></template
      >
    </nav>
  </header>
  <main><RouterView /></main>
  <footer>4S 店预约试驾系统 · 试驾资格及驾照由门店线下核验</footer>
</template>

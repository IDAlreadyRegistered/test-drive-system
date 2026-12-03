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
    await router.push('/login')
  } catch (e) {
    ElMessage.error(errorMessage(e))
  }
}
</script>
<template>
  <header class="site-header">
    <RouterLink class="brand" to="/admin">TEST DRIVE<span>门店管理</span></RouterLink>
    <nav aria-label="管理导航">
      <RouterLink to="/admin">概览</RouterLink
      ><RouterLink to="/admin/reservations">预约管理</RouterLink>
      <RouterLink to="/admin/resources">门店与时段</RouterLink
      ><RouterLink to="/">客户首页</RouterLink> <span>{{ account?.username }}</span
      ><button class="link-button" @click="leave">退出</button>
    </nav>
  </header>
  <main class="admin-main"><RouterView /></main>
  <footer>门店管理 · 所有数据与操作仅限当前账户所属门店</footer>
</template>

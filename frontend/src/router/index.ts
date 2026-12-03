import { createRouter, createWebHistory } from 'vue-router'
import CustomerLayout from '../layouts/CustomerLayout.vue'
import AdminLayout from '../layouts/AdminLayout.vue'
import { account, loadAccount } from '../composables/auth'

/** 应用路由与导航器；页面守卫只改善交互，权限仍由服务端判断。 */
export const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/',
      component: CustomerLayout,
      children: [
        { path: '', component: () => import('../views/customer/HomeView.vue') },
        { path: 'login', component: () => import('../views/customer/LoginView.vue') },
        { path: 'register', component: () => import('../views/customer/LoginView.vue') },
        { path: 'dealers/:id', component: () => import('../views/customer/DealerView.vue') },
        {
          path: 'reservations',
          component: () => import('../views/customer/ReservationsView.vue'),
          meta: { auth: true },
        },
        {
          path: 'reservations/:id',
          component: () => import('../views/customer/ReservationDetailView.vue'),
          meta: { auth: true },
        },
      ],
    },
    {
      path: '/admin',
      component: AdminLayout,
      meta: { auth: true, admin: true },
      children: [
        { path: '', component: () => import('../views/admin/OverviewView.vue') },
        {
          path: 'reservations',
          component: () => import('../views/customer/ReservationsView.vue'),
          props: { admin: true },
        },
        {
          path: 'reservations/:id',
          component: () => import('../views/customer/ReservationDetailView.vue'),
          props: { admin: true },
        },
        { path: 'resources', component: () => import('../views/admin/ResourcesView.vue') },
      ],
    },
    { path: '/:pathMatch(.*)*', redirect: '/' },
  ],
})

/** 路由守卫负责登录提示和页面分区，真实角色及数据范围仍由服务端校验。 */
router.beforeEach(async (to) => {
  await loadAccount()
  if (to.meta.auth && !account.value) {
    return { path: '/login', query: { next: to.fullPath } }
  }
  if (to.meta.admin && account.value?.role !== 'STORE_ADMIN') {
    return '/'
  }
  if (to.path.startsWith('/reservations') && account.value?.role === 'STORE_ADMIN') {
    return '/admin/reservations'
  }
})

/** 私有页会话失效时卸载旧视图，避免继续展示页面内存中的预约快照。 */
window.addEventListener('auth-expired', () => {
  const current = router.currentRoute.value
  if (current.meta.auth) {
    void router.replace({ path: '/login', query: { next: current.fullPath } })
  }
})

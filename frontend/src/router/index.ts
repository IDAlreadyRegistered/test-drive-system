import { createRouter, createWebHistory } from 'vue-router'
import CustomerLayout from '../layouts/CustomerLayout.vue'
import AdminLayout from '../layouts/AdminLayout.vue'

export const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/',
      component: CustomerLayout,
      children: [{ path: '', component: () => import('../views/customer/HomeView.vue') }],
    },
    {
      path: '/admin',
      component: AdminLayout,
      children: [{ path: '', component: () => import('../views/admin/OverviewView.vue') }],
    },
    { path: '/:pathMatch(.*)*', redirect: '/' },
  ],
})

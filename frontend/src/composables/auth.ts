import { ref } from 'vue'
import { request } from '../api/http'
import type { Account } from '../types/api'

/** 当前已认证身份；不保存密码或Session凭据。 */
export const account = ref<Account | null>(null)
/** 是否已完成本轮身份探测，避免每次导航重复请求。 */
let initialized = false
/** 正在进行的身份探测，多个导航复用同一个请求。 */
let pending: Promise<void> | null = null
/** 当前标签页预约草稿的存储键，内容按账户ID隔离。 */
export const draftKey = 'test-drive-reservation-draft'

window.addEventListener('auth-expired', () => {
  account.value = null
  initialized = false
})
/** 按需加载当前身份，复用并发探测，不把浏览器缓存当作服务端授权。 */
export async function loadAccount(): Promise<void> {
  if (initialized) {
    return
  }
  if (pending) {
    return pending
  }
  pending = (async () => {
    try {
      account.value = await request<Account>('/auth/me')
    } catch {
      account.value = null
    } finally {
      initialized = true
      pending = null
    }
  })()
  return pending
}
/** 保存登录结果；若切换账户，先移除其他客户的预约草稿。 */
export function setAccount(value: Account): void {
  const stored = sessionStorage.getItem(draftKey)
  if (stored) {
    try {
      if ((JSON.parse(stored) as { owner: string }).owner !== value.id) {
        sessionStorage.removeItem(draftKey)
      }
    } catch {
      sessionStorage.removeItem(draftKey)
    }
  }
  account.value = value
  initialized = true
}
/** 使服务端会话失效后清理身份和本标签页草稿。 */
export async function logout(): Promise<void> {
  await request<void>('/auth/logout', { method: 'POST' })
  account.value = null
  initialized = true
  sessionStorage.removeItem(draftKey)
}

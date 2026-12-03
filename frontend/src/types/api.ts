export interface Account {
  /** 账户唯一标识。 */ id: string /** 规范化账户名。 */
  username: string /** 可信角色CUSTOMER或STORE_ADMIN。 */
  role: 'CUSTOMER' | 'STORE_ADMIN' /** 所属门店ID；客户身份中为空。 */
  dealerId: string | null
}
export interface Dealer {
  /** 门店唯一标识。 */ id: string /** 门店展示名称。 */
  name: string /** 门店所在城市。 */
  city: string /** 门店地址。 */
  address: string /** 门店联系电话。 */
  phone: string /** 本地营业开始时间。 */
  businessOpen: string /** 本地营业结束时间。 */
  businessClose: string
}
export interface Model {
  /** 全局车型唯一标识。 */ id: string /** 车型展示名称。 */
  name: string /** 车型展示说明。 */
  description: string /** 本店车型是否上架。 */
  enabled: boolean
}
export interface Slot {
  /** 时段唯一标识。 */ id: string /** 全局车型ID。 */
  modelId: string /** 车型展示名或预约快照。 */
  modelName: string /** 试驾开始UTC时刻。 */
  startAt: string /** 试驾结束UTC时刻。 */
  endAt: string /** 容量，范围1至20。 */
  capacity: number /** 已分配及保留历史名额。 */
  allocatedCount: number /** 容量减已分配量。 */
  remaining: number /** 是否允许新预约。 */
  open: boolean /** 本店车型是否上架。 */
  enabled: boolean /** 服务端综合校验后的可约结果。 */
  bookable: boolean /** 不可约原因，可约时为空字符串。 */
  unavailableReason: string
}
export interface History {
  /** 变更前状态，首次提交为空。 */ fromStatus: string | null /** 变更后状态。 */
  toStatus: string /** 操作者角色，自动过期为SYSTEM。 */
  actorRole: string /** 状态变更原因。 */
  reason: string /** 记录创建UTC时刻。 */
  createdAt: string
}
export interface Reservation {
  /** 预约唯一标识。 */ id: string /** 完整UUID预约编号，不是访问凭证。 */
  reservationNo: string /** 预约所属门店ID。 */
  dealerId: string /** 创建时门店名称快照。 */
  dealerName: string /** 创建时门店地址快照。 */
  dealerAddress: string /** 全局车型ID。 */
  modelId: string /** 车型展示名或预约快照。 */
  modelName: string /** 试驾开始UTC时刻。 */
  startAt: string /** 试驾结束UTC时刻。 */
  endAt: string /** 服务端预约状态。 */
  status: string /** 预约联系人。 */
  contactName: string /** 列表脱敏号码，授权详情为完整号码。 */
  contactPhone: string /** 客户可选备注。 */
  note: string /** 记录创建UTC时刻。 */
  createdAt: string /** 按发生顺序返回的状态历史。 */
  history: History[]
}
export interface Page<T> {
  /** 当前页记录。 */ items: T[] /** 页码，从1开始。 */
  page: number /** 每页条数。 */
  size: number /** 符合筛选的总数。 */
  total: number
}
export interface Dashboard {
  /** 符合筛选的总数。 */ total: number /** 本店全部未来待处理数量。 */
  pending: number /** 指定日期已完成数量。 */
  completed: number /** 指定日期未到店数量。 */
  noShow: number
}
/** 服务端预约状态的中文展示，不在前端自行推断状态转换。 */
export const statuses: Record<string, string> = {
  PENDING: '待门店确认',
  CONFIRMED: '已确认',
  CANCELLED: '已取消',
  REJECTED: '已拒绝',
  EXPIRED: '已过期',
  COMPLETED: '已完成',
  NO_SHOW: '未到店',
}
/** 按Shanghai时区展示服务端UTC时刻，仅用于显示。 */
export function dateText(value: string): string {
  return new Date(value).toLocaleString('zh-CN', { timeZone: 'Asia/Shanghai', hour12: false })
}
/** 获取Shanghai本地日期及偏移，作为页面筛选初值；预约规则仍由服务器校验。 */
export function localDate(offset = 0): string {
  const day = new Date(Date.now() + offset * 86400000)
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone: 'Asia/Shanghai',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).formatToParts(day)
  // 按字段组装日期，避免依赖不同浏览器的本地化分隔符。
  const part = (name: string) => parts.find((p) => p.type === name)!.value
  return `${part('year')}-${part('month')}-${part('day')}`
}

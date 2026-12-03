export interface SystemInfo {
  application: string
  stage: string
}

/** 只验证骨架连通性；认证与通用错误处理在T008实现。 */
export async function getSystemInfo(signal: AbortSignal): Promise<SystemInfo> {
  const response = await fetch('/api/v1/system/info', { credentials: 'same-origin', signal })
  if (!response.ok) throw new Error('暂时无法连接服务')
  return response.json() as Promise<SystemInfo>
}

export class ApiError extends Error {
  /**
   * 保留可读错误与定位信息，页面不依赖原始网络异常。
   * @param status HTTP状态；0表示网络结果未知。
   * @param code 服务端稳定业务码或客户端网络错误码。
   * @param message 可直接展示的错误提示。
   * @param requestId 服务端关联请求号，网络失败时为空。
   */
  constructor(
    public status: number,
    public code: string,
    message: string,
    public requestId = '',
  ) {
    super(message)
  }
}

/** 当前会话CSRF令牌，登录/退出或令牌失效后重新获取。 */
let csrf: { headerName: string; token: string } | null = null

/** 发送同源类型化请求，统一处理CSRF、超时和稳定错误；写请求不自动重放。 */
export async function request<T>(
  path: string,
  options: { method?: string; body?: unknown; key?: string; form?: URLSearchParams } = {},
): Promise<T> {
  const method = options.method ?? 'GET'
  const headers: Record<string, string> = { Accept: 'application/json' }
  if (method !== 'GET') {
    if (!csrf) {
      let response: Response
      try {
        response = await fetch('/api/v1/auth/csrf', {
          credentials: 'same-origin',
          signal: AbortSignal.timeout(15000),
        })
      } catch {
        throw new ApiError(0, 'NETWORK_ERROR', '暂时无法获取安全令牌，请保留表单并稍后重试')
      }
      if (!response.ok) {
        throw new ApiError(response.status, 'CSRF_UNAVAILABLE', '暂时无法获取安全令牌，请稍后重试')
      }
      csrf = (await response.json()) as { headerName: string; token: string }
    }
    headers[csrf!.headerName] = csrf!.token
  }
  let body: string | URLSearchParams | undefined
  if (options.form) {
    body = options.form
    headers['Content-Type'] = 'application/x-www-form-urlencoded'
  } else if (options.body !== undefined) {
    body = JSON.stringify(options.body)
    headers['Content-Type'] = 'application/json'
  }
  if (options.key) {
    headers['Idempotency-Key'] = options.key
  }
  let response: Response
  try {
    response = await fetch('/api/v1' + path, {
      method,
      headers,
      body,
      credentials: 'same-origin',
      signal: AbortSignal.timeout(15000),
    })
  } catch {
    throw new ApiError(
      0,
      'NETWORK_ERROR',
      '请求结果暂时无法确认，请保留表单并重试；预约会沿用原请求号',
    )
  }
  if (!response.ok) {
    const error = (await response.json().catch(() => ({}))) as {
      code?: string
      message?: string
      requestId?: string
    }
    if (response.status === 401) {
      csrf = null
      window.dispatchEvent(new Event('auth-expired'))
    }
    if (error.code === 'CSRF_INVALID') {
      csrf = null
    }
    throw new ApiError(
      response.status,
      error.code ?? 'REQUEST_FAILED',
      error.message ?? '操作失败，请稍后重试',
      error.requestId,
    )
  }
  if (path === '/auth/login' || path === '/auth/logout') {
    csrf = null
  }
  if (response.status === 204 || response.headers.get('Content-Length') === '0') {
    return undefined as T
  }
  const text = await response.text()
  return text ? (JSON.parse(text) as T) : (undefined as T)
}

/** 把已知API失败转换为可读提示，同时保留关联请求号。 */
export function errorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    return error.message + (error.requestId ? `（请求号 ${error.requestId}）` : '')
  }
  return error instanceof Error ? error.message : '操作失败，请重试'
}

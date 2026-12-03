# HTTP 契约

前缀 `/api/v1`；DTO 定义位于 test-drive-client 的 ApiDtos.java。时间为 ISO 8601 UTC，业务日期按 Asia/Shanghai。除登录外写请求使用 JSON；登录沿用 Spring Security 的 `application/x-www-form-urlencoded`，字段为 `username`、`password`。

## 身份与安全

先 `GET /auth/csrf` 得到 `{headerName,token}` 和匿名 Session Cookie，再在所有写请求上携带该 header 和同源 Cookie。登录成功返回 AccountResponse，轮换 Session ID；登录/退出后重新获取 CSRF。`POST /auth/logout` 返回204。Cookie 为 HttpOnly、SameSite=Lax，prod 强制 Secure。不使用 localStorage Token。

`POST /auth/register` 请求 `{username,password}`，返回201及客户身份；用户名3～40位字母数字下划线/连字符，忽略大小写；密码至少12字符、UTF-8最多72字节。注册不会接受 role/dealerId 作为授权依据。`GET /auth/me` 返回当前身份，无会话返回401。

## 资源与预约

| 方法 | 路径 | 输入/结果 |
| --- | --- | --- |
| GET | `/dealers?city=`、`/dealers/{id}` | 公开门店 |
| GET | `/dealers/{id}/models` | 上架车型 |
| GET | `/dealers/{id}/slots?modelId=&date=YYYY-MM-DD` | 时段、容量、remaining、bookable、unavailableReason |
| POST | `/reservations` | CUSTOMER；必传 UUID `Idempotency-Key`；首次201，重放200，同参数返回同一预约当前状态；Location 指向详情 |
| GET | `/reservations?status=&page=1&size=20` | 仅本人；分页 `{items,page,size,total}`，size 1～100 |
| GET | `/reservations/{id}` | 本人详情及历史 |
| POST | `/reservations/{id}/cancel` | 本人取消，无需请求体 |
| GET | `/admin/reservations?status=&date=&page=1&size=20` | 仅本店 |
| GET | `/admin/reservations/{id}` | 本店详情及历史 |
| POST | `/admin/reservations/{id}/confirm`、`.../complete`、`.../no-show` | 无需请求体；由服务端检查时间/状态 |
| POST | `/admin/reservations/{id}/reject` | `{reason}`，非空，最多200字符 |
| GET | `/admin/dashboard?date=` | total（当天全部）、pending（所有未来待处理）、completed/noShow（当天） |
| GET / PUT | `/admin/dealer` | PUT: name/address/phone/businessOpen/businessClose，城市不修改 |
| GET | `/admin/models` | 全局车型及本店 enabled |
| PUT | `/admin/models/{modelId}` | `{enabled}`，建立本店关系或上下架 |
| GET | `/admin/slots?modelId=&date=` | 本店指定日期，含下架/关闭资源 |
| POST | `/admin/slots` | `{modelId,startAt,capacity}`，容量1～20、营业时间内整点一小时 |
| PATCH | `/admin/slots/{id}` | `{capacity,open}`，不修改时间/资源，容量不能低于已分配量 |

预约请求：`{slotId,contactName,contactPhone,note,noticeVersion:"v1",noticeAccepted:true}`。联系人最多30字符，手机号为11位、以1开头，备注最多200字符。规范化参数摘要与请求号绑定，修改参数须用新请求号。不可在参数中指定 userId/dealerId/modelId/time。

所有管理端接口要求 STORE_ADMIN，客户接口要求 CUSTOMER。具体资源跨账户/跨门店访问统一404；错误角色403。列表手机号脱敏，授权详情返回完整号码；领域对象、DO、密码散列和 Session ID 不出现在业务响应中。

## 失败与重试

失败格式 `{code,message,requestId,fieldErrors}`，响应头 `X-Request-Id`。常见码：400 VALIDATION_ERROR/NOTICE_REQUIRED；401 UNAUTHENTICATED/INVALID_CREDENTIALS；403 FORBIDDEN/CSRF_INVALID；404 RESOURCE_NOT_FOUND；409 SLOT_FULL/SLOT_UNAVAILABLE/USER_TIME_CONFLICT/BOOKING_WINDOW_CLOSED/IDEMPOTENCY_CONFLICT/INVALID_STATUS/CAPACITY_BELOW_ALLOCATED；429 RATE_LIMITED；503 SERVICE_BUSY；500 INTERNAL_ERROR。

认证端点直连IP每15分钟最多60个POST请求（登录与注册共用）；反向代理部署时需按实际入口配置外层限流。CSRF_INVALID 后刷新令牌再由用户重试。网络失败、超时或503时保留原创建请求号，前端不自动重放写操作。过期待确认预约的操作会先提交过期/释放，再在HTTP边界返回409，不能把释放随错误一起回滚。

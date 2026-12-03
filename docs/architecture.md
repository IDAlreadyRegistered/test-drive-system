# 后端架构

本仓库是独立Java后端，前端在 [test-drive-web](https://github.com/IDAlreadyRegistered/test-drive-web)。系统规则见[需求](requirements.md)，服务契约见[API](api.md)，本仓库实施范围见[Spec](../specs/001-test-drive/spec.md)。分仓不改变HTTP协议、数据库结构或业务规则。

## 模块与对象

```text
start -> adapter, app, infrastructure
adapter -> app, client
app -> client, domain
infrastructure -> domain
domain -> 纯Java，无框架依赖
```

六个Maven模块直接位于仓库根目录，由根pom.xml聚合；没有外层backend父目录。

| 模块 | 职责 |
| --- | --- |
| client | 请求/响应DTO，不导入domain或DO |
| adapter | Controller、Security、CSRF/错误边界、过期调度 |
| app | ActorContext、用例、数据范围、事务、领域结果到client响应的转换 |
| domain | Reservation、TestDriveSlot、TimeRange、BookingPolicy与Repository/PasswordHasher端口 |
| infrastructure | MyBatis仓储、Mapper、DO、BCrypt/JDBC技术适配、dev初始化 |
| start | 主类、Profile、Flyway迁移和JUnit/MySQL集成验证 |

Controller不访问Mapper，app不导入infrastructure。请求必要时转应用命令；app可直接实现client响应，不为相同字段再建结果对象。DO与领域在infrastructure显式转换，领域对象和DO不作为HTTP响应。

参考a-good-day-agent的六模块、构造器注入、领域端口及命名风格，保留本项目独立规则。不会复制其支付/AI业务、旧H2配置或无用抽象；采用COLA分层不等于引入整套COLA组件。

## 领域与一致性

Reservation维护合法状态转换与有效过期状态；TestDriveSlot维护`0 <= allocatedCount <= capacity`；TimeRange使用半开区间；BookingPolicy定义Shanghai时区、14天窗口（今天至+13天）、至少30分钟提前量、营业时间内整点60分钟。

PENDING立即占位，CONFIRMED继续占位；取消/拒绝/过期释放一次；完成/未到店保留历史分配量。确认/取消/拒绝须在开始前；完成须已开始；未到店须结束15分钟后。规则由服务端Clock判断，不信任浏览器时间。

写事务为READ_COMMITTED，统一锁序：目标客户account → dealer_model → slot → reservation。客户锁保障跨店撞期，门店车型锁排序上下架与提交，时段锁保障容量。资源编辑只获取需要的门店车型/时段锁；门店资料单独锁dealer。锁后重读状态与可信时刻，事务内不调用外部网络。

创建幂等号为客户范围UUID；长度前缀编码的SHA-256绑定规范化slotId、联系人、电话、备注和须知版本。首次201，成功重放200并返回同一预约当前状态；同号异参409。占位、预约、成功请求号与历史共事务，失败整体回滚。

状态历史与容量变更共事务；资源审计同样共事务。上下架先确保关系存在，锁后读取真实before值。相同微秒的状态历史按P0合法转换顺序打破平局。所有接口实现/父类重写显式@Override。

过期入口在启动与每分钟触发，每批最多100条，每条独立事务，失败留待重试。详情/有界列表与操作复用过期处理；筛选、total和概览以有效状态统一计算。到期操作先提交EXPIRED/释放，再由HTTP边界提示409，避免释放随异常回滚。

## 存储与身份

MySQL8.0.16+、InnoDB、utf8mb4；V1迁移包含8张业务表与2张JDBC Session表。后续迁移只追加。唯一键约束用户名、门店车型、车型/整点时段、预约编号和客户/请求号；CHECK保护时段长度、容量与状态。UTC写DATETIME(6)，JDBC连接会话统一UTC。

Spring Security表单登录、JDBC Session、BCrypt12、CSRF；登录轮换Session，退出失效。Cookie HttpOnly/SameSite=Lax，prod Secure。每次业务入口重新读取有效账户；角色、userId和dealerId来自可信主体。注册固定CUSTOMER。客户仅本人、管理员仅本店；跨资源统一404，错角色403。

列表手机号脱敏，授权详情才返回完整电话；公开目录不含客户数据。错误带requestId，不向前端返回SQL、堆栈或凭据；日志只保留必要ID/错误类型。认证端点按直连IP有界节流，15分钟共60次POST，外层代理部署按实际入口补充限流。

## 配置与运行

application.yml导入可选根config/application-local.properties。dev/test/prod分别使用显式数据源；test库名必须以_test结尾且不同于业务库。dev演示初始化需显式开关和密码，prod/test不装配。skeleton只验证无数据库装配，不能替代MySQL验证。

本仓库只执行Maven/数据库相关检查；前端独立安装、构建和发布。开发联调通过前端Vite `/api` 代理；部署由同源反向代理托管静态页面并转发API，后端不打包Vue产物。HTTP契约改动须同步对端消费契约及联调结果。

单元测试覆盖时间/状态/容量；真实MySQL覆盖行锁、幂等、并发、回滚和JDBC会话；MockMvc覆盖HTTP权限/CSRF/错误。不能用H2或Mock证明MySQL锁行为。执行结果见[验证记录](verification.md)，构建与打包见根README。

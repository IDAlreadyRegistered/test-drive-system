# 4S 店预约试驾系统架构设计

版本：v1.0（待实现设计）  
日期：2026-12-03  
需求基线：[需求说明书](requirements.md)

## 1. 设计依据与取舍

本方案采用前后端分离、模块化单体和六模块 COLA。目标由一个 Java 进程、一个 MySQL 数据库完成核心事务，Vue 应用分别提供客户与管理界面。当前已完成六模块、Vue布局及skeleton连通性验证；业务、迁移和性能目标仍待实现，实际结果见[验证记录](verification.md)。

### 1.1 参考仓库的核实结果

已读取 `D:/code/a-good-day-agent` 的根 POM、模块 POM、README、`.codex/rules/`，并检查 `PointsController → PointsApplicationService → PointsStorePort/Points.Wallet` 调用链及账户设计文档。

| 参考内容 | 当前核实结果 | 本项目采用方式 |
| --- | --- | --- |
| 根 POM | 六个真实 Maven 模块，Java 17、Spring Boot 3.5.7 | 复用六模块组织；本题选择 Java 21、Spring Boot 3.5.4 |
| 命名 | Controller、ApplicationService、领域 Port、DO、Request/Response | 沿用职责与命名，不要求逐类复制 |
| 业务链路 | Controller 映射协议，app 编排事务，领域对象维护余额规则，Port 屏蔽存储 | 用于预约、时段和身份边界 |
| 规则文件 | 部分仍描述单模块目录、H2 和旧 Agent 功能；与当前 POM/README 不一致 | 以已核实代码为参照，为新项目写独立规范 |
| 模块依赖 | 现有 adapter 直接依赖 domain，infrastructure 依赖 client 等 | 新项目采用下文明确的最小依赖，不复制这些额外耦合 |
| 技术能力 | 当前仓库已使用 MySQL、MyBatis-Plus | 采用熟悉的存储方式，不继承模型、支付、照片等业务依赖 |

这是风格参考，不是把其他仓库所有规则移植为本项目强制约束。设计优先复用框架能力，不为普通查询引入事件总线、通用工作流、Redis、MQ、分布式锁或完整 COLA 组件套件。

### 1.2 技术基线

| 部位 | 选择 | 原因 |
| --- | --- | --- |
| 前端 | Vue 3 + TypeScript + Vite；Vue Router、Element Plus | 遵循题目建议，快速实现客户表单与管理列表 |
| 后端 | Java 21、Spring Boot 3.5.4、Spring MVC | 与题目建议对齐；不移植参考仓库的 Java 17 或 AI 技术栈 |
| 身份 | Spring Security、Spring Session JDBC、BCrypt | 复用会话、CSRF、密码编码等框架能力 |
| 数据访问 | MyBatis-Plus，复杂条件/行锁用明确 Mapper SQL | 常规 CRUD 简洁，并发语义可审核 |
| 数据库 | MySQL 8.0.16+，InnoDB，utf8mb4 | 事务、唯一约束、行锁及检查约束 |
| 迁移 | Flyway，包含 MySQL 支持模块 | 版本化建表，不依赖手工修改数据库 |
| 测试 | JUnit 5、Spring Boot Test；MySQL 集成测试 | 真实验证唯一键、锁和回滚；不使用 H2 证明 MySQL 并发行为 |
| 前端验证 | 类型检查、构建；少量 Playwright 核心流程 | 覆盖真实跨端流程，避免仅验证组件内部实现 |

Vue、组件库、MyBatis-Plus、Flyway 等补丁版本在搭建工程时核对 Java 21 / Boot 3.5.4 兼容性并锁定；本设计未宣称这些版本是最新版本。普通请求直接用 fetch 封装，暂不引入额外状态管理库，身份状态采用简单 composable。

## 2. 系统结构与代码布局

```mermaid
flowchart LR
    U[客户浏览器] --> WEB[Vue 客户区与管理区]
    A[门店管理员浏览器] --> WEB
    WEB -->|同源 /api/v1| AD[adapter HTTP / Security]
    AD --> APP[app 用例与事务]
    APP --> DOM[domain 预约与时段规则 / 端口]
    INF[infrastructure 仓储与技术适配] -.实现.-> DOM
    INF --> DB[(MySQL)]
    JOB[定时过期入口] --> APP
```

```text
test-drive-system/
├─ README.md                         # 后续补启动、演示和真实验证记录
├─ AGENTS.md                         # 本项目协作规则
├─ .agents/skills/                   # 开发、DDD、审核与单测技能快照
├─ .opencodereview/rule.json          # 项目审核规则
├─ docs/
│  ├─ requirements.md
│  └─ architecture.md
├─ specs/001-test-drive/
│  ├─ spec.md                        # P0 场景与完成定义
│  ├─ plan.md                        # 分阶段实施与验证计划
│  └─ tasks.md                       # 待实施任务与追踪
├─ backend/
│  ├─ pom.xml                       # 父 POM，统一依赖版本
│  ├─ test-drive-client/
│  ├─ test-drive-adapter/
│  ├─ test-drive-app/
│  ├─ test-drive-domain/
│  ├─ test-drive-infrastructure/
│  └─ test-drive-start/
├─ frontend/                        # 独立 Vue 构建工程及依赖锁文件
├─ scripts/                         # 初始化、运行、验证、打包
└─ compose.yaml                     # 本地 MySQL；应用容器化按交付需要补充
```

以上是工程与后续目标目录，当前已建立backend六模块、frontend、docs、specs、AGENTS.md、项目技能、审核规则及compose准备配置；scripts、数据库迁移与业务用例后续补充。技能来源和逐轮审核流程见 [技能说明](skills.md)。统一包名前缀为 `com.shenglang.liu.testdrive`，后续层内按 reservation、catalog、identity 等业务职责组织。

### 2.1 COLA 模块职责与依赖

```mermaid
flowchart TD
    start --> adapter
    start --> app
    start --> infrastructure
    adapter --> app
    adapter --> client
    app --> client
    app --> domain
    infrastructure --> domain
```

| 模块 | 典型内容 | 禁止事项 |
| --- | --- | --- |
| client | CreateReservationRequest、ReservationResponse、PageResponse、ErrorResponse、服务契约（确有需要时） | 不引用 domain/DO，不返回 ORM 实体 |
| adapter | ReservationController、AdminReservationController、GlobalExceptionHandler、Security 配置、定时任务入口 | 不调用 Mapper，不处理容量与状态转换规则 |
| app | ReservationApplicationService、SlotApplicationService、查询用例、命令/结果对象、事务和权限编排 | 不依赖 infrastructure，不写数据库 SQL |
| domain | Reservation、TestDriveSlot、TimeRange、领域异常、Repository/QueryPort | 不依赖 Spring、Servlet、MyBatis、client 或数据库类型 |
| infrastructure | Repository 实现、Mapper、DO、SQL、Session JDBC 装配、密码与安全身份适配 | 不决定预约状态是否合法 |
| start | Spring Boot 主类、配置、迁移资源、最终装配、集成测试 | 不承载业务编排 |

DTO → app Command → domain；domain/app Result → DTO；DO ↔ domain 转换仅在 infrastructure 内部。adapter 的结果映射不得要求导入 domain 类型。简单查询通过 domain 的专用 QueryPort 返回不可变业务投影，再由 app/adapter 转响应，不强行加载聚合或新增 Maven 模块。

app 使用 Spring 事务能力组织本地事务，domain 保持纯 Java。Security 配置在 adapter，infrastructure 可提供实现标准 Spring Security 接口的身份查询适配器，由 start 装配；双方没有业务 Maven 依赖。领域时间以显式 now 参数传入，app 注入 Clock，方便边界时间测试。

## 3. 业务边界与领域模型

| 边界 | 负责内容 | 协作方式 |
| --- | --- | --- |
| identity | 客户/管理员身份、账户状态、门店归属 | app 接收可信 ActorContext，不从请求体接受身份 |
| catalog | 门店展示、全局车型、本店车型开放状态 | 为预约提供可约资格；普通资料更新不引入复杂聚合 |
| reservation | 可约时段、名额分配、预约生命周期和操作历史 | 同一数据库事务维护跨聚合一致性 |

P0 的时段与预约共同构成预约业务边界，不人为拆成微服务。预约聚合与时段聚合保持小型，各自有明确不变量，通过应用事务协调；不用领域事件模拟本地原子事务。

| 模型 | 关键数据/行为 | 不变量 |
| --- | --- | --- |
| Reservation 聚合根 | userId、slotId、门店/车型/时间快照、联系人、status；confirm/cancel/reject/expire/complete/markNoShow | 只允许需求状态机中的转换；归属与预约资源创建后不可变 |
| TestDriveSlot 聚合根 | dealerModelId、TimeRange、capacity、allocatedCount、开放标记；allocate/release/changeCapacity/close | `0 ≤ allocatedCount ≤ capacity`；资源和时间不可修改 |
| TimeRange 值对象 | startAt、endAt；overlaps、hasStarted | 开始早于结束，半开区间比较 |
| BookingPolicy 领域策略 | 预约窗口、提前量、用户时间冲突判断 | 使用可信 now 和已锁定资源，不自行查库或取系统时间 |
| ReservationHistory | 原/新状态、actor、reason、occurredAt | 与状态变更同事务追加，不可修改 |

Reservation 决定是否允许转换，app 根据成功转换组织名额变动和历史写入。重复同状态动作在 app 识别后直接返回已有结果，不再次调用 release。Repository 通过业务命名暴露读取/加锁/保存，不能把 MyBatis Wrapper 或通用 Mapper 传入 app。

建议端口：ReservationRepository、SlotRepository、DealerModelRepository、AccountRepository、ReservationQueryPort、DealerQueryPort、PasswordHasher。为少量真实差异保留接口，不先建设 BaseRepository、通用执行器或插件扩展点。

## 4. 数据模型

以下为逻辑表与关键约束，具体 SQL 在实施阶段写入 Flyway。业务 ID 采用服务端 UUID 字符串；MySQL 业务外键使用约束保证关系，所有表使用 InnoDB。

| 表 | 核心字段 | 关键约束/索引 |
| --- | --- | --- |
| account | id、username、password_hash、role、dealer_id、enabled | username 唯一；CUSTOMER 无门店，STORE_ADMIN 必须有门店 |
| dealer | id、name、city、address、phone、business_open、business_close | city 索引；营业时间不跨午夜 |
| vehicle_model | id、name、description、image_path | P0 通过演示数据建立全局目录 |
| dealer_model | id、dealer_id、model_id、enabled | `(dealer_id, model_id)` 唯一 |
| test_drive_slot | id、dealer_model_id、start_at、end_at、capacity、allocated_count、open | `(dealer_model_id, start_at)` 唯一；容量及计数 CHECK |
| reservation | id、reservation_no、user_id、slot_id、dealer_id、model_id、start_at、end_at、status、contact_name、contact_phone、note、snapshot、request_key、request_hash、created_at、updated_at | reservation_no 唯一；`(user_id, request_key)` 唯一；`(user_id,status,start_at)`、`(dealer_id,start_at,status)`、`(status,start_at)` 索引 |
| reservation_history | id、reservation_id、from_status、to_status、actor_id、actor_role、reason、created_at | `(reservation_id,created_at,id)` 索引；初始化历史 from_status 为空 |
| operation_audit | id、actor_id、dealer_id、resource_type、resource_id、before_value、after_value、request_id、created_at | `(dealer_id,created_at,id)` 索引；仅保存必要的非敏感资源变更字段 |
| SPRING_SESSION 等 | 框架定义 | JDBC Session 表由固定迁移管理，不依赖运行期自动建表 |

门店和车型冗余字段取自服务端锁定后的 slot 关系，用于列表与隔离，不接受客户输入。业务记录不硬删除，外键不级联删除预约历史。预约编号可直接基于完整 UUID 编码，避免截断导致碰撞；编号不是访问凭证。

时刻以 UTC 存入 `DATETIME(6)`，JDBC/连接会话统一 UTC；Java 使用 Instant，按 Asia/Shanghai 解析营业日期及展示。API 时刻使用带偏移量的 ISO 8601，日期筛选采用 `YYYY-MM-DD` 并按门店时区转换成 UTC 范围。不能依赖数据库主机本地时区。

`allocated_count` 精确定义为该时段当前 PENDING、CONFIRMED、COMPLETED、NO_SHOW 的记录数量。COMPLETED/NO_SHOW 只可能出现在已经开始的时段，保留其历史名额；其余三个终态不占名额。可用量是容量减分配量，还必须同时满足开放、上架和提前量条件。即使定时任务稍有延迟，过去时段也不可被再次售卖。

固定整点 60 分钟规则使“不重叠”可以由 start 唯一约束和时间校验共同保证；未来支持任意时长时，必须增加时间范围冲突的串行化处理，不能仅沿用该唯一键。

## 5. 事务、并发与幂等

### 5.1 统一锁顺序

所有预约写入采用短本地事务，涉及的锁统一按下列顺序获取：

1. 目标客户 account 行（不是当前管理员的 account 行）。
2. dealer_model 行。
3. test_drive_slot 行。
4. reservation 行。

只获取实际需要的锁；资源编辑不锁客户，只按 dealer_model → slot 顺序。由预约 ID 发起操作时可先只读定位关联 ID，但授权及状态必须在锁定后重新校验。P0 不存在一次锁多个时段的改约用例。所有路径遵守顺序，不在拿到 slot 锁后再补 account 锁。

客户行锁串行化该客户的预约创建与状态修改，防止同时在两个不同 slot 绕过撞期检查。dealer_model 行锁让下架与预约提交明确排序，也串行化本车型时段编辑；此粒度适合演示负载，测出瓶颈再缩小锁范围。slot 行锁处理最后一个名额和容量修改，不采用 JVM synchronized 保障数据库一致性。

事务隔离级别拟用 READ_COMMITTED：取得客户锁后查询重叠的 PENDING/CONFIRMED，必须看到前一事务已提交记录。禁止事务开始前查出结果后直接据此创建。

### 5.2 创建预约流程

```mermaid
sequenceDiagram
    participant C as 客户端
    participant W as Controller
    participant A as ApplicationService
    participant D as Domain
    participant DB as MySQL
    C->>W: POST reservations + Idempotency-Key
    W->>A: 可信Actor + CreateCommand
    A->>DB: 开事务，锁客户，查询请求号
    alt 已成功创建
        A-->>C: 同参数返回已有预约；不同参数409
    else 新请求
        A->>DB: 锁dealer_model与slot，读取重叠预约
        A->>D: 校验时间、上架、容量与撞期；allocate
        A->>DB: 保存slot、reservation及history
        A->>DB: 提交事务
        A-->>C: 201 + 预约信息
    end
```

冲突查询为 `existing.start_at < newEnd AND existing.end_at > newStart`，不限制门店，状态条件为 CONFIRMED 或尚未到开始时间的 PENDING。到期但尚未被任务落库的 PENDING 按业务已过期处理，不应阻碍新预约；其旧时段已不可新约，由过期用例释放名额。请求中的 slotId 唯一确定资源，不允许客户同时指定另一套 dealerId/modelId/time。保存任何一步失败时，名额、预约、历史和请求号绑定一起回滚。

数据库唯一键是幂等兜底；首次创建返回 201，成功重放返回 200 和同一预约当前状态（即使已取消），不得重新占位。请求号使用客户端 UUID，参数摘要覆盖 slotId、规范化联系人、手机号、备注和须知版本；相同业务参数未使用同一请求号仍受撞期规则约束。失败请求不持久化成功凭据，后续重试可重新校验。跨客户使用相同请求号互不影响。

### 5.3 状态变更与释放

- confirm：锁定并校验 PENDING、未到开始时间，改 CONFIRMED，名额不变。
- cancel/reject/expire：领域验证后改变状态、slot.release、追加历史，同事务提交；计数更新同时使用非负保护，异常必须整体回滚。
- complete/no-show：按时刻和状态转换，不释放名额；终态不能再次转换为其他状态。
- changeCapacity：锁 dealer_model、slot 后用领域对象验证，数据库 CHECK 再兜底。
- 任何动作都先验证数据范围，再处理重复动作；重放不得泄漏别人预约信息。

数据库死锁或锁等待超时返回可重试的 SERVICE_BUSY，回滚整个事务。客户端用原请求号重试创建；状态动作本身具备同动作幂等。P0 不对未知失败无限重试，数据库事务内不进行短信、邮件或其他网络调用。

### 5.4 到期处理

adapter 中每分钟触发一次调度入口，调用 app 分批扫描 `PENDING AND start_at <= now`，每批最多 100 条，每条独立事务并按统一顺序加锁后复查。服务启动时执行同样的补扫描，不假设上次进程正常退出。

用户查询、管理员操作和概览查询遇到到期 PENDING 时，调用同一个过期用例完成相关记录的补处理，再读取展示结果；查询补处理只面向当前账户/门店和有界页，不能借查询无限扫描全库。过滤、分页计数和概览统一以有效状态判断：`PENDING 且 start_at <= now` 视为 EXPIRED，不能因补处理批次未覆盖而仍计入待处理。confirm 与 expire 并发由状态、锁和当前时刻共同裁定。任务失败保留 PENDING 并记录错误，下次重试；不得先落库标 EXPIRED 再异步释放。

NO_SHOW 由门店显式操作，不自动推断客户未到店。过期任务重复运行、多实例同时扫描均通过行锁与终态检查防止重复释放；第一版仍按单应用实例部署，会话和预约一致性不依赖内存锁。

## 6. HTTP 契约

前缀统一 `/api/v1`，JSON 使用 camelCase。成功直接返回类型化响应；分页为 `{items,page,size,total}`，page 从 1 开始。接口文档/OpenAPI 在实现时根据最终 DTO 生成或维护，以下为实施基线。

| 方法 | 路径 | 权限/用途 |
| --- | --- | --- |
| GET | `/auth/csrf` | 取得 CSRF token，包括登录/注册前 |
| POST | `/auth/register`、`/auth/login`、`/auth/logout` | 客户注册；共用登录/退出 |
| GET | `/auth/me` | 当前身份、角色、所属门店 |
| GET | `/dealers`、`/dealers/{id}` | 公开门店查询 |
| GET | `/dealers/{id}/models` | 本店上架车型 |
| GET | `/dealers/{id}/slots?modelId=&date=` | 可约列表与不可约原因 |
| POST | `/reservations` | CUSTOMER 创建，必传 Idempotency-Key |
| GET | `/reservations`、`/reservations/{id}` | CUSTOMER 个人列表/详情 |
| POST | `/reservations/{id}/cancel` | CUSTOMER 取消 |
| GET | `/admin/reservations`、`/admin/reservations/{id}` | STORE_ADMIN 本店列表/详情 |
| POST | `/admin/reservations/{id}/confirm`、`.../reject` | 确认/拒绝 |
| POST | `/admin/reservations/{id}/complete`、`.../no-show` | 完成/未到店 |
| GET | `/admin/dashboard?date=` | 本店概览 |
| GET / PUT | `/admin/dealer` | 本店资料 |
| GET | `/admin/models` | 本店车型关系及可选择的全局车型目录 |
| PUT | `/admin/models/{modelId}` | 建立本店车型关系或改变 enabled；目录车型必须存在 |
| GET / POST | `/admin/slots` | 本店时段列表/创建 |
| PATCH | `/admin/slots/{id}` | 修改 capacity/open，不允许修改资源及时间 |

创建请求示例（slotId 为实际查询获得的 ID）：

```json
{
  "slotId": "9b2b3d55-d385-4f8d-9db6-21462d048a04",
  "contactName": "演示客户",
  "contactPhone": "13800000000",
  "note": "希望了解驾驶辅助功能",
  "noticeVersion": "v1",
  "noticeAccepted": true
}
```

预约响应包含 id、reservationNo、门店/车型/时间快照、status、脱敏联系人信息及操作历史。创建响应包含 Location；本店管理员详情返回联系所需完整号码。客户详情可查看自己的号码。DTO 不含 passwordHash、内部锁字段或 Session ID。

错误体统一为 `{code,message,requestId}`，参数错误可附 `fieldErrors`。

| HTTP | 业务码示例 | 前端行为 |
| --- | --- | --- |
| 400 | VALIDATION_ERROR、NOTICE_REQUIRED | 保留表单，定位字段 |
| 401 | UNAUTHENTICATED | 登录并保留选择 |
| 403 | FORBIDDEN、CSRF_INVALID | 提示权限或刷新安全令牌 |
| 404 | RESOURCE_NOT_FOUND | 不暴露归属信息 |
| 409 | SLOT_FULL、SLOT_UNAVAILABLE、BOOKING_WINDOW_CLOSED、USER_TIME_CONFLICT、INVALID_STATUS、IDEMPOTENCY_CONFLICT、CAPACITY_BELOW_ALLOCATED | 展示具体提示并刷新相关数据 |
| 503 | SERVICE_BUSY | 提示稍后重试，沿用请求号 |
| 500 | INTERNAL_ERROR | 通用失败提示并显示 requestId |

## 7. 身份、安全与审计

- Spring Session JDBC 保存会话，Cookie 使用 HttpOnly、SameSite=Lax，外部 HTTPS 环境启用 Secure。登录轮换会话 ID，退出失效会话，建议空闲超时 30 分钟。
- Spring Security 保护写请求的 CSRF token，登录/注册同样受保护。前端 fetch 带凭据和 CSRF header。采用 Vite 开发代理、部署同源反向代理，默认不开放任意来源 CORS。
- 注册 DTO 不包含可设置角色/门店的字段。管理员由迁移后的演示初始化建立；密码由本地环境变量提供并在初始化时编码，不提交明文固定密码。
- app 校验角色及目标归属；所有管理查询的 SQL 强制附加可信 dealerId，客户查询附加可信 userId。具体资源不存在/越权统一 404，角色不符返回 403。
- 对认证失败提供一致提示，不泄漏密码散列或数据库异常。登录入口增加单实例有界节流；公网部署再由可信入口补充限流，不为此预先引入 Redis。
- 演示数据使用虚构联系人和本地静态车型配图，不调用未配置的短信或外部图片服务。生产隐私保留/删除策略需要另定，P0 不假定已满足真实运营合规要求。
- 状态历史与业务变更共事务；资源修改记录操作者、对象 ID、前后非敏感字段及 requestId，审计保存失败则业务回滚。日志不打印请求体和完整手机号。

## 8. 前端结构

```text
frontend/src/
├─ api/                # fetch、CSRF、错误解析及业务接口
├─ router/             # 客户与管理路由、登录/角色守卫
├─ layouts/            # CustomerLayout / AdminLayout
├─ views/customer/     # 门店、预约确认、我的预约
├─ views/admin/        # 工作台、预约列表、门店资源
├─ composables/        # 当前身份、请求状态等少量共享能力
├─ components/         # 时段选择、状态标签、空态
└─ types/              # 前后端契约类型
```

共享状态只保存当前身份和必要页面上下文，预约结果以服务端为准。一次提交意图生成一个请求号，响应不确定时保留该请求号；用户修改参数或明确发起新预约时生成新号。按钮禁用只改善体验，真正幂等由后端保证。退出/切换账户清空客户表单与管理缓存。

## 9. 配置、启动与交付设计

配置采用 `application.yml`、`application-dev.yml`、`application-test.yml`、`application-prod.yml`。业务规则通过 `BookingProperties` 集中定义，当前基线为时区 Asia/Shanghai、预约窗口 14 天、提前量 30 分钟、时长 60 分钟、未到店宽限 15 分钟。

必需环境变量包括数据库地址/账户/密码，演示初始化开关及管理员密码。`.env.example` 只放变量名和无敏感占位值；prod 禁止演示初始化，没有必要配置应拒绝启动。

Flyway：`V1__core_schema.sql` 管理业务表和 Session 表；后续迁移只追加；演示账号/相对当前日期的排班由 dev 专用幂等初始化器生成，避免写死日期后演示失效。初始化器不得重置已有预约、密码或名额，prod 不装配。普通账号注册不依赖短信服务。

预期本地步骤：启动 MySQL → 注入本地配置 → 后端迁移/初始化并启动 → 前端安装锁定依赖并启动 → 使用 README 中的演示账户流程验证。最终 README 需要写入实际运行过的命令与结果；当前不虚构尚未存在的脚本入口。构建打包需同时覆盖后端 start 汇总模块和 Vue 产物。

骨架阶段额外提供显式的`skeleton` Profile，仅排除数据源、Flyway、JDBC Session与自动生成用户配置，供启动/HTTP装配验证；Security仍默认拒绝未开放入口。该Profile不加载dev/test数据源、不证明数据库可用，不替代后续真实MySQL验收。默认Profile仍为dev，T004完成前使用README的显式skeleton启动命令。

部署采用反向代理托管前端静态文件并将 `/api` 转发到 Java；数据库单独持久化。健康检查只公开必要存活/就绪信息，不向外暴露配置与环境变量。应用错误带 requestId，成功请求不刷冗余 info 日志。

## 10. 验证计划与追踪

| 层级 | 关键验证 | 对应需求 |
| --- | --- | --- |
| domain 单元测试 | 所有状态转换、提前量边界、半开区间、容量增减、过期和未到店时间 | BR-01～18 |
| app 用例测试 | 权限上下文、重复动作、事务失败、保存历史、请求摘要冲突 | AC-04～09、12 |
| MySQL 集成测试 | 20 用户争抢最后 1 个名额、同用户抢两个重叠时段、容量调整与预约并发、取消/确认竞争、回滚、重复过期 | NFR-02/03、AC-02～10、12 |
| HTTP/Security 测试 | 无会话、CSRF、客户/门店越权、资源 404、DTO 与错误码 | AC-07、NFR-04～06 |
| 前端与浏览器 | 类型检查/构建；客户预约→管理员确认→完成；取消后名额恢复；移动端失败反馈 | AC-01/05/11 |
| 运行与重启 | 迁移、新库启动、重复初始化、预约/会话恢复、过期补处理 | FR-09/10、NFR-01/09 |

并发验证必须使用多个独立数据库连接和起跑屏障，检查成功数量、预约表、名额计数和历史记录，不能仅依赖 HTTP 状态码。集成测试使用隔离测试库或 Testcontainers MySQL；执行前确认连接不是业务库。没有 Docker 时可用明确配置的独立 MySQL 测试库，禁止静默降级 H2 后声称并发验证通过。

实施后以 Maven 汇总构建、前端类型检查/构建、核心 MySQL 测试和浏览器闭环为完成门槛。测试失败或环境缺失应在验证记录写清实际范围；不写未经运行的“全部通过”。文档/源码变更执行空白和差异检查，交付包排除凭据与生成缓存。

## 11. 设计结论与演进条件

| 决策 | 当前理由 | 何时调整 |
| --- | --- | --- |
| 模块化单体 | 跨聚合预约和名额可直接用本地事务保证 | 存在独立团队/部署和明确拆分收益时再讨论服务化 |
| 人工确认即占位 | 用户不在确认阶段遭遇二次抢名额 | 若待处理积压明显，再设计更短确认期限与提醒 |
| 门店车型名额制 | 在有限范围内完整处理资源约束 | 确需 VIN/顾问排班时引入实体资源与冲突规则 |
| 客户行锁 + 资源行锁 | 同时解决跨时段用户撞期与最后名额竞争 | 实测锁竞争成为瓶颈后再优化粒度 |
| 无实时通知 | 可刷新查询完成闭环，避免外部账号阻碍演示 | 有明确渠道后引入事务 Outbox 与发送重试 |
| 工程规则独立维护 | 保留参考风格，消除旧文档漂移 | 实施过程中发现新约束则同步更新 AGENTS/Spec |

主要限制：客户联系方式未经短信验证；没有真实车辆/人员调度；已确认预约暂不支持门店主动撤销；单时区、固定整点一小时。它们在需求中已显式约定，不应在演示中宣称为已实现能力。第一阶段先以 P0 验收证明关键闭环和一致性，再按余量扩展。

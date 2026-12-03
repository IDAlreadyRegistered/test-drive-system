# 工程验证记录

## 2026-12-03 本地功能验证

按用户时间要求聚焦已启动的独立前端5173/后端8080与项目MySQL13307，不新增测试框架或业务代码。浏览器实际验证注册/错误密码/登录/退出、公开目录与时段、创建/列表筛选/详情、门店确认、客户取消及名额恢复、门店拒绝与原因同步、概览、资料保存并恢复、车型上下架、时段创建/容量修改/关闭开放。列表号码脱敏，客户管理入口被拦截；提前完成/未到店被拒绝并保持已确认。核心流程未发现阻断问题。

缩小范围前已启动的根Maven test完成36项，0失败/0错误/0跳过，显式隔离_test库；不把它等同浏览器全功能验证。完成/未到店成功及自动过期未在本轮页面等待验证，跨门店越权、并发及恢复也不作为本轮页面覆盖。虚构新增预约均已取消/拒绝，新建时段保留供演示。前端详细记录在其独立仓库docs/verification.md。

本轮文档交付使用OCR delegate解析规则并由当前模型核对页面与测试结果；total_files=1、reviewed_files=1、skipped_files=0、coverage_rate=100%，无未解决问题。

## 2026-12-03：后端独立分仓

从15f514f保留原Git历史，将backend父pom与六模块移到根目录；frontend源码迁往独立[test-drive-web](https://github.com/IDAlreadyRegistered/test-drive-web)。按原提交逐项比对Java、POM、配置和迁移内容一致；当前Git清单没有前端源码。历史记录中的backend/frontend路径保留为当时事实，当前构建以根README为准。

实际执行根`scripts/Verify.ps1 -MySql -JdkHome ...`：六模块汇总verify通过，36项0失败/0错误/0跳过。新根目录JAR实际启动8080；独立前端5173通过代理完成门店取数、CSRF登录、预约列表与退出。前端检查在其自身仓库执行，不属于本仓构建。

本仓Java/DDD/单测技能通过quick_validate；原有OCR上游快照的compatibility字段不被本机通用校验器接受，保留其元数据，另行完成YAML、引用及两仓快照/许可证字节比对。新布局的链接、配置解析、凭据排除与源码包分别检查；review见[分仓审核](reviews/2026-12-03-repository-split.md)。本轮没有数据库结构或业务规则变更。

## 2026-12-03：Override规范补充

在三个仓储实现、两个过滤器及测试MutableClock补齐33处`@Override`，并写入AGENTS及Java开发技能。通过接口/父类声明和编译核对，未改变方法体或业务逻辑。JDK21下执行start汇总`mvn test`，显式隔离MySQL测试库，36项0失败/0错误/0跳过；本轮无前端变更，未重复构建前端。源码包更新为119文件，审核见[Override审核](reviews/2026-12-03-override.md)。

## 2026-12-03：P0业务与交付验收

范围：T006～T027，US-01～06；S-01～12、AC-01～12。环境为Windows、Ryzen 9 7945HX（16核/32线程）、约15.7GiB内存，JDK21.0.13.1、Maven3.9.4、Node24.22.3/npm10.7.0、MySQL8.0.34。开发/测试库继续使用本项目独立localhost:13307实例，没有修改机器原有MySQL服务。

### 构建与自动验证

实际执行 `scripts/Verify.ps1 -MySql`，显式传入JDK21、Node24与npm-cli.js路径；后端汇总verify、前端npm ci/vue-tsc/Vite生产构建、差异检查通过。补充HTTP错误脱敏、营业时间边界与统一过期历史后，按相同环境再次执行后端汇总verify：**36项，0失败、0错误、0跳过**。对应原始日志在本机忽略目录，不随源码泄露运行数据。

| 测试 | 项数 | 实际覆盖 |
| --- | --- | --- |
| DatabaseBootstrapTest | 1 | 真实MySQL迁移/重复初始化，已有密码/名额/关闭状态及营业时间保留，CHECK拒绝超额 |
| DomainRulesTest | 10 | 合法/非法转换、终态、整点时段/营业时间、30分钟与14天边界、半开区间、完成/未到店界限 |
| ReservationIntegrationTest | 18 | 20用户抢容量1恰好1成功；同用户跨店重叠只成功1笔；相邻允许；UUID重放/并发重放；快照；取消/确认与完成/未到店竞争；缩容/关闭/下架竞争；归属404；过期一次释放；历史与资源审计失败回滚；新车型关系与并发审计before值 |
| HttpSecurityIntegrationTest | 3 | 真实GET CSRF+JDBC Cookie登录、注册强制CUSTOMER、Session轮换/退出、401/403/404、Unicode密码字节边界、实际HTTP创建/确认/取消与归属 |
| ErrorContractTest | 1 | HTTP边界注入锁异常/内部异常，503/500稳定JSON、requestId一致、无数据库细节；这不是数据库故障压测 |
| SkeletonApplicationTest | 3 | 无数据库装配、默认拒绝、健康详情保护 |

数据库测试使用独立连接和起跑屏障；断言最终名额、预约及历史，不以Mock证明行锁。回滚验证仅在历史/资源审计端口注入失败，其余存储与事务均为真实MySQL，不依赖SUPER或全局数据库开关。无需测试库时会明确跳过，不能把该模式记为完整通过。

测试期间曾发现MyBatis Mapper重载方法导致历史INSERT未注册，已改为独立insertHistory/selectHistory并验证真实历史落库。固定Clock还暴露同时间戳历史顺序不稳定，已按P0合法转换顺序消除平局。其他中间失败包括测试账户没有触发器SUPER权限（改为端口故障注入）、模板标签错误（修复后类型检查通过）和运行中JAR占用（停止本项目进程后构建）；没有禁用有效断言。

### 浏览器与移动端

使用本地真实前后端与MySQL，虚构测试客户和南京管理员完成：客户登录→选择I3/当日16点→提交PENDING→门店确认CONFIRMED→客户取消CANCELLED。详情历史依次为提交/确认/取消，客户列表号码脱敏。门店提前点击完成返回409且状态保持CONFIRMED；资源页容量2→3→2、关闭→开放成功，已有预约仍可查看并处理。

390×844视口下完成预约列表和表单检查，无页面横向溢出，字段/须知/提交按钮可用。两个同源标签页模拟会话失效：另一页退出，原页先收到CSRF_INVALID，再次提交跳登录；同一账户登录后恢复日期、车型、时段、联系人、手机号、备注与须知，提交成功并取消。主动退出/切换客户或管理员后未带入旧表单。

最终版本还复验了访客先选择X3、2026-12-07、11点，登录后恢复该完整选择，未退回默认车型/日期。最后目视检查移动端表单并恢复默认视口。成功完成/未到店由固定Clock的真实MySQL用例验证，浏览器未等待实际时刻或伪造完成状态；未建立Playwright自动化测试套件。

规范整理后使用最终JAR再次验证客户登录与预约分页；从另一标签页退出后，原私有页点击刷新跳转`/login?next=/reservations`，原预约表格已卸载，未继续显示失效会话的快照。

### 重启与初始化脚本

停止本项目Java进程，再启动打包JAR：原JDBC Session Cookie仍能GET me，之前取消预约及三条历史保持不变。停机期间在独立开发库构造一条明确标记为测试夹具的、已到期PENDING及allocated_count=1；重启后，在调用该预约详情之前直接查询数据库，已为EXPIRED、计数0、历史2条，证明启动补扫描执行，后续扫描不重复释放。

`Initialize-LocalMySql.ps1`另在忽略目录的全新隔离副本、13308端口实际运行：新实例/双库/随机凭据建立成功，再运行不改变配置散列。随后只停止该临时实例；没有覆盖主开发库或原服务。PowerShell脚本语法检查通过。默认初始化脚本遇已有配置只提示，不负责数据库重启。

### 性能采样（NFR-08）

同机回环、上述机器，单Java实例和独立MySQL；采样时2店/4车型关系、449时段（448演示+1恢复夹具），采样结束34条预约。Python标准库HTTP客户端、实会话/CSRF；按有序样本的ceil(0.95*n)计算p95，无人为延时。

| 操作 | 样本/并发 | p95 | 最大值 |
| --- | --- | --- | --- |
| GET /api/v1/dealers | 100 / 5 | 34.22ms | 48.03ms |
| POST /api/v1/reservations | 30 / 1 | 47.59ms | 106.42ms |

写入每次使用新UUID并真实创建成功，两次样本间取消释放；不是仅采样幂等读取。该本地小数据量采样满足p95<1秒目标，不推导为公网、大数据量、持续高并发或生产容量承诺。最后的审计锁修复不改变预约创建/列表调用链；并发一致性以独立MySQL测试为证。

### 交付边界

按用户补充要求整理可读性和注释：Java方法/成员字段、record参数，以及前端接口字段、页面状态和请求方法均有简短说明；字段和多步处理不挤在一行，条件/循环使用大括号。通过Java语法树逐项核对50个源码中的276个显式方法、77个成员字段（含状态常量）及44个record的250个参数。没有新增业务功能、运行时依赖或通用框架。整理后再次执行Verify.ps1 -MySql，36项0失败/0错误/0跳过；最后的前端控制块整理后再次类型检查/构建通过。

需求、架构、Spec、任务、HTTP协议、演示说明与实际实现已对齐；审核见[P0审核记录](reviews/2026-12-03-p0.md)。源码ZIP更新为118文件，完整性、逐项源码字节比对、本地凭据排除、JSON/YAML/POM解析和本地Markdown链接按最终包复验。本次未执行Docker路径、公网部署、生产级负载或真实短信/VIN调度；这些不计入P0已实现能力。

## 2026-12-03：M0数据库基础

使用项目独立MySQL8.0.34进程，绑定127.0.0.1:13307，数据位于忽略目录；没有改动机器原有MySQL服务。开发库test_drive与测试库test_drive_test隔离，随机凭据保存在Git忽略的config/application-local.properties，未写入提交。

V1建立8张业务表及2张Spring Session表。DatabaseBootstrapTest使用显式测试库，证明迁移、重复初始化、现有密码/容量/关闭状态保留、CHECK拒绝超售。与骨架测试合计4项，0失败/0错误/0跳过；Java21汇总verify通过。dev打包启动实际迁移并初始化两店演示资源。

审核见[数据库审核](reviews/2026-12-03-database.md)。T004/T005完成，身份与预约功能继续按计划实施。

## 2026-12-03：T001～T003工程骨架

范围为六模块、前端构建和skeleton装配，尚未实现预约业务、Flyway迁移、数据库Session表或dev演示数据。任务状态和测试范围不得扩大解释为P0完成。

### 环境核实

| 工具 | 本次实际使用/核实 | 说明 |
| --- | --- | --- |
| Java | 21.0.13.1 | 本机默认17，构建进程显式指定JDK21，无全局修改 |
| Maven | 3.9.4 | enforcer检查Java21/Maven3.9+ |
| Node | 24.22.3 | 默认18；使用已安装的新版Node显式执行npm CLI |
| npm | 10.7.0 | 旧npm.cmd优先选择其同目录Node18，改为新版Node执行npm-cli.js |
| MySQL | 8.0.34 | 二进制版本已核实；现有服务停止，未连接/修改业务库 |
| Docker/测试库 | 未发现Docker命令，未建立测试库 | T004/T005及MySQL集成验证仍未完成 |

依赖锁定：Boot3.5.4、MyBatis-Plus3.5.12（Flyway/JDBC/Session由Boot管理）；Vue3.5.46、Vue Router4.6.4、Element Plus2.14.9、Vite8.4.1、plugin-vue6.1.1、TypeScript5.9.3、vue-tsc3.3.14。前端生成package-lock.json。

### 后端构建与装配

在JDK21终端从根目录执行：

```powershell
mvn -f backend/pom.xml -pl test-drive-start -am clean verify -B -ntp
```

结果：父工程及六模块全部SUCCESS，产出可执行start JAR；SkeletonApplicationTest共3项，0失败、0错误、0跳过。测试仅验证Controller→app装配、管理入口拒绝与健康检查不暴露详情，不涉及数据库或预约领域。

审核后统一工程版本为0.1.0。复建时曾因本轮运行中的旧JAR被Windows占用而clean失败；停止本轮验证进程后重新执行同一汇总验证命令。原始最终日志保存在本机忽略目录`.artifacts/backend-verify.log`，不将该次中间失败掩盖为首次即通过。

打包JAR以`--spring.profiles.active=skeleton`启动成功，分别实际验证18080及默认8080端口。HTTP结果：

- `GET /api/v1/system/info` → 200，application=test-drive-system、stage=skeleton。
- `GET /actuator/health` → 200，仅status=UP。
- `GET /api/v1/admin/reservations` → 401，没有临时开放的管理后门。

### 前端构建与浏览器

使用已安装Node24执行npm CLI完成`npm install --no-audit --no-fund`和`npm run build`；vue-tsc通过，Vite产物生成。首次全量注册组件导致约1MB主脚本，按需导入后重新构建通过，主脚本约101KB，无该chunk体积警告。

浏览器实际访问客户首页与/admin布局，均显示“服务已连接”，验证Vite→后端API代理。客户入口明确禁用“即将开放”，管理端标明未提供业务功能，无伪造客户/预约数据。客户/管理路由往返正常，当前访问的控制台error记录为空。已目视检查桌面页面布局；移动端完整业务流程尚未验证。

### 未执行范围

- MySQL迁移、真实身份/CSRF登录流、业务并发和回滚、演示初始化、重启业务恢复。
- 预约状态机单测与前端业务端到端测试：对应业务尚未实现。
- Docker Compose启动：只提供准备配置，本机未执行。
- 无远程代码推送。本轮GitHub仓库创建状态以最终交付与远程核实为准。

审核流程与发现见[骨架审核记录](reviews/2026-12-03-skeleton.md)。

# 项目协作规则

适用范围：本Java后端仓库全部文件。前端独立在[test-drive-web](https://github.com/IDAlreadyRegistered/test-drive-web)，使用其自己的AGENTS、skills与Spec。本文指导人工与AI修改工程，不是产品运行时的Agent配置。

## 1. 先读什么

开始任务前按需读取以下材料，并检查实际文件、构建配置和工作区改动：

1. [需求说明书](docs/requirements.md)：功能范围、BR 业务规则、AC 验收标准。
2. [架构设计](docs/architecture.md)：模块、对象边界、事务、数据库和 HTTP 契约。
3. [P0 Spec](specs/001-test-drive/spec.md)：本轮实施范围与场景追踪。
4. [实施计划](specs/001-test-drive/plan.md)与[任务清单](specs/001-test-drive/tasks.md)：顺序、依赖及完成证据。

当前仓库已实现P0客户预约、门店处理、资源管理、迁移和演示数据。实际测试、浏览器、重启及性能证据见docs/verification.md，任务追踪见specs/001-test-drive/tasks.md。计划不能当成验证结果，后续任务范围仍以用户当轮指令为准。

用户明确的新要求优先于本项目既有设计；需求变化时同步修改受影响的规则、契约和 Spec。发现代码与文档不一致，先核实原因，再修正本次涉及的部分，不自行把偏差认定为正确设计。

## 2. 项目边界

- 实现4S预约试驾的后端API与持久化，负责规则、权限及数据一致性；页面由独立前端仓库负责。
- 本仓库技术基线为Java21、Spring Boot3.5.4、MySQL；依赖版本由根pom管理。
- 六个真实COLA Maven模块直接位于根目录；构建不调用Node、不依赖相邻前端目录。参考仓库仅提供风格，不复制其其他业务或旧配置。
- P1 改约、真实短信、VIN/人员调度等不混入 P0；确需改变范围时先更新设计，再实现。

## 3. COLA 硬边界

```text
start -> adapter, app, infrastructure
adapter -> app, client
app -> client, domain
infrastructure -> domain
domain -> 无其他业务模块依赖
```

- `client`：对外 DTO/必要契约；`adapter`：HTTP、安全与调度入口；`app`：用例、授权和事务编排。
- `domain`：预约/时段行为、业务异常、端口；`infrastructure`：DO、Mapper、SQL、仓储和技术适配；`start`：启动装配与资源。
- domain 保持纯 Java，不导入 Spring、Servlet、MyBatis 或持久化对象。app 不导入 infrastructure，Controller 不调用 Mapper。
- 请求DTO可转换为应用命令；app可直接实现/返回client响应契约，不为相同字段再造一套结果对象。领域/DO只在内层显式转换，不得直接向前端返回领域聚合或DO。
- 命名使用 `*Controller`、`*ApplicationService`、`*Repository`/`*Port`、`*DO`、`*Request`/`*Response`。接口只表达真实边界，不为每个类机械建立接口。

## 4. 预约一致性

- 状态转换和容量不变量归领域对象；app 在同一数据库事务保存名额、预约与历史。
- 锁顺序固定为目标客户 account → dealer_model → slot → reservation；仅锁实际需要的行，不倒序补锁。
- 创建预约必须同时保障最后名额不超售、同用户跨店不撞期、请求号重放不重复创建。
- 当前时刻由服务端 Clock 提供；业务判断使用锁定后的可信时刻，不能信任浏览器时间。
- 取消、拒绝、过期只释放一次；完成和未到店保留历史名额。过期任务和用户操作复用同一业务用例。
- 业务资源不得硬删除；Flyway 迁移只追加，不改写已执行迁移。事务内不进行外部网络调用。

具体状态、时间和名额定义以需求 BR-01～BR-18 及架构“领域与一致性”“存储与身份”为准，不另造一套相近规则。

## 5. 身份与数据

- userId、role、dealerId 来自可信会话；所有资源查询和写操作校验角色与归属。前端路由守卫只改善体验。
- 采用 Spring Security、JDBC Session、BCrypt 和 CSRF；不自行另建 Token 协议或接受客户指定管理员角色。
- 客户查询限定自身，门店查询限定本店。具体资源不存在和无权访问统一 404；公开接口不返回客户信息。
- 密码、会话凭据、完整手机号不进入普通日志或提交文件；配置示例不放真实凭据。
- 演示初始化仅在 dev 启用，使用虚构数据，不覆盖已有账户、预约和名额。测试只连接明确隔离的测试库。

## 6. 实现与验证

- 修改前先沿实际调用链确认职责，复用已有工程能力和框架机制；不为 P0 添加通用工作流、Redis、MQ 或分布式锁。
- Java与文档统一 UTF-8；注释说明业务约束、事务原因和不直观的边界，不逐行翻译代码。
- 代码优先可读：Java四空格缩进，不把多个字段或多步处理挤在一行；条件/循环使用大括号。方法和成员字段补简短业务注释，record参数用@param说明。注释与实现同步，不为可扩展性提前引入通用框架。
- 实现接口或重写父类的方法必须显式添加`@Override`，包括测试替身；构造器和普通辅助方法不添加。
- 异常在统一处理器转换为稳定错误码、可读消息和 requestId；Controller 不散落异常兜底，不暴露堆栈。
- HTTP提供稳定的失败、身份失效和幂等语义；页面状态由独立前端实现。协议变更须同步对端消费契约及联调。
- 业务验证围绕状态机、并发、回滚、权限及端到端行为，不写仅复述实现的测试。数据库并发必须使用 MySQL 与独立连接。
- 按实际修改运行受影响模块及根pom的start汇总构建与相关验证；本仓库不运行前端检查。仅改文档时检查引用、任务关联和格式。
- 使用 Git 的工程执行 `git diff --check`；尚无 Git 时执行等效文档/差异检查，不为检查而擅自初始化或提交仓库。
- 测试执行前检查 Profile、数据源及外部副作用。环境缺失时记录缺口，不降级后宣称原目标通过。

## 7. Spec 与交付记录

- 按 tasks.md 的依赖推进；只在实现存在且完成项的验证有证据时勾选。
- 尚未执行的任务保持 `[ ]`，不得把计划、静态阅读或模型推断写成运行结果。
- 改动业务规则先更新需求，改动模块/协议先更新架构，再更新 Spec/任务映射，避免多处定义漂移。
- 每次交付简述文件变更、实际验证和剩余限制。运行命令以当前 POM、package.json、脚本为准；命令不存在时先建立，不能声称运行成功。
- 源码包排除真实凭据、本地数据库、node_modules、target 等缓存；AI 协作材料只保留本项目可复用约束，不复制个人记忆文件。

## 8. 必用技能与每轮提交审核

项目内技能及来源见 [技能说明](docs/skills.md)。按照任务加载：

- Java/Spring/MyBatis/SQL 开发使用 [java-development-guidelines](.agents/skills/java-development-guidelines/SKILL.md)；DDD/COLA 设计和分层变更同时使用 [ddd-cola-development](.agents/skills/ddd-cola-development/SKILL.md)。
- 编写、修改、审核测试或评估业务变更测试范围时使用 [test-drive-unit-testing](.agents/skills/test-drive-unit-testing/SKILL.md)。纯文档修改不编造单测运行。
- **每轮交付有文件改动、每次 Git commit 和 PR 更新之前，必须使用 code review 技能完成审核。** 默认使用 [open-code-review-delegate](.agents/skills/open-code-review-delegate/SKILL.md)，OCR 解析文件/规则，由当前模型实际逐文件审核；已配置独立 provider 且用户选择时可使用 [open-code-review](.agents/skills/open-code-review/SKILL.md)。无需为了同一次变更重复运行两种模式。
- 审核覆盖本轮代码、测试、配置、脚本及文档。完整记录 reviewed/skipped、发现及证据；仅执行 preview/rule、测试通过或查看 diff 都不算完成审核。
- 核对默认排除文件；Markdown 等被工具按扩展名排除但属于本轮任务的文件，按技能说明补充解析规则并审核，不静默漏掉。
- 修复后运行相关验证并复审最终文件。未解决的 Critical/High 或影响正确性、权限、一致性的 Medium 不得标为可提交；有环境缺口或跳过文件必须说明，不能记作通过。
- 每轮结论简述所用审核模式、范围、发现/修复与未覆盖项；详见 [审核流程](docs/skills.md)。没有 Git 时可在隔离临时快照中按该流程审核，不擅自给源目录初始化或提交。

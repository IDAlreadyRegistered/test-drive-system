---
name: java-development-guidelines
description: 在本项目编写、修改或审核 Java、Spring、MyBatis 与 SQL 时，检查命名、异常、日志、集合、并发、持久化和对象边界。依据阿里巴巴公开 Java 规范与项目架构整理的项目技能，不是阿里官方发布的 Skill。
---

# Java 开发规范

先读取仓库根目录 AGENTS.md，以及本次受影响的需求规则、架构与已有代码。按变更范围应用下列检查，不以通用手册替代本项目明确的 COLA 边界。

## 编写与审核

1. 类名使用 UpperCamelCase，变量/方法使用 lowerCamelCase，常量使用 UPPER_SNAKE_CASE；Controller、ApplicationService、Port/Repository、DO、Request/Response 采用项目约定。
2. 使用构造器注入；配置集中绑定。不要把全部 Service 机械拆成接口和 Impl，也不要引入没有真实复用需求的 Base 类。
3. 输入在协议边界校验，领域继续维护业务不变量；身份和门店归属取可信会话，不接受前端伪造。
4. 明确 null/空集合/不存在资源语义；枚举与状态转换集中管理；业务时间使用 Clock/显式参数，不依赖机器默认时区。
5. 集合避免边遍历边非法修改；自定义对象作为键时核对 equals/hashCode。共享可变状态先判断是否必要，数据库一致性不能只靠 JVM 锁。
6. SQL 使用绑定参数，列表有界分页；检查查询条件、索引和租户/账户范围；避免 N+1 查询与无限制扫描。锁、唯一键、CHECK 和事务按架构验证。
7. 异常区分业务失败与技术失败，由统一入口映射；不吞异常、不在 Controller 散落兜底，不向前端暴露 SQL 或堆栈。
8. 日志保留 requestId、资源 ID 和必要失败上下文，禁止打印密码、Session token、完整手机号及整个请求体。
9. 领域规则归 domain，事务和授权编排归 app，Mapper/DO/数据库异常适配归 infrastructure。DTO 与 DO 不越层传递。
10. 注释说明业务原因与并发/事务约束；公开聚合行为和端口描述重要参数、失败语义和一致性约定。
11. 实现接口或重写父类的方法显式添加 `@Override`，包括测试替身；核对真实签名，不给构造器或普通辅助方法误加。

修改后运行与行为风险相匹配的验证，再按根 AGENTS.md 的每轮提交审核门槛完成 review。审查发现需给出具体位置、触发条件与影响，不把风格偏好伪装成业务缺陷。

## 来源与适配

官方参考：[Alibaba Java Coding Guidelines](https://github.com/alibaba/Alibaba-Java-Coding-Guidelines/tree/9ba11055f980d74be520bccdc86b17fc255fc30d) 与 [P3C](https://github.com/alibaba/p3c/tree/6c59c8c36ecd8722c712d5685b8c3822c1c8b030)。本文是本项目整理的检查流程，不是手册全文或官方 Skill；不继承旧手册中与本项目架构不同的 SOA 分层/接口模板。具体来源和本地技能快照见根目录 docs/skills.md。

# 工程验证记录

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

# Test Drive · 后端

Java 21 + Spring Boot 3.5.4 + MySQL 的预约试驾服务，采用六模块 COLA。客户认证、预约/名额、门店权限、自动过期和持久化在本仓库实现。

前端独立维护在 [test-drive-web](https://github.com/IDAlreadyRegistered/test-drive-web)，本仓库不包含 Vue 源码或 Node 构建。

设计入口：[系统需求](docs/requirements.md)、[后端架构](docs/architecture.md)、[后端Spec](specs/001-test-drive/spec.md)、[HTTP契约](docs/api.md)。修改前读 [AGENTS.md](AGENTS.md)，技能见[说明](docs/skills.md)。

## 环境与启动

需要 JDK21、Maven3.9+、MySQL8.0.16+。Windows脚本使用PowerShell7.2+。开发与测试分别使用 `test_drive`、`test_drive_test`，测试库名必须以 `_test` 结尾。

从仓库根目录执行。已有MySQL发行目录时，可建立项目独立实例（默认127.0.0.1:13307）：

```powershell
./scripts/Initialize-LocalMySql.ps1 -MySqlHome 'D:\develop\mysql-8.0.34-winx64'
./scripts/Verify.ps1 -MySql
java -jar test-drive-start/target/test-drive-start-0.1.0.jar
```

初始化只操作本项目忽略目录 `.artifacts/mysql-data`，随机数据库/演示密码保存在忽略的 `config/application-local.properties`。已有配置或非空数据不会覆盖；已有配置时只提示，不负责数据库重启。

也可自备空库并设置 `.env.example` 所列 `APP_DATABASE_*`、`APP_TEST_DATABASE_*`。开发演示需 `APP_DEMO_ENABLED=true` 和至少12字符的 `APP_DEMO_PASSWORD`。Spring不自动读取根`.env`；它供可选Compose使用，Compose路径未在本机验证，测试库需另建。

若终端Java太旧，验证脚本可传 `-JdkHome`，不改全局工具配置。构建前停止运行中的本项目JAR，避免Windows文件占用。

默认dev启动，监听127.0.0.1:8080，健康检查为 `/actuator/health`。显式开启演示初始化后提供 `customer-demo`、`admin-nanjing`、`admin-shanghai`；密码只取本地配置。两店/两车型/未来14天排班幂等补齐，不覆盖已有密码、容量、关闭状态和预约。

## 验证与交付

```powershell
mvn -f pom.xml -pl test-drive-start -am verify -B -ntp
./scripts/Package-Source.ps1
```

完整验证建议使用 `Verify.ps1 -MySql`：它注入明确的隔离测试配置，执行后端汇总verify及差异检查。未指定MySQL时集成测试可能跳过，不能当作完整验收。打包输出 `.artifacts/test-drive-system-source.zip`，仅包含本后端源码、迁移、规范、skills、spec和文档，不包含本地凭据、数据库或构建缓存。

联调时另行克隆并启动前端，其Vite开发代理转发 `/api` 到本服务。演示步骤见[联调指南](docs/demo.md)，执行证据见[验证记录](docs/verification.md)。

```text
pom.xml                     Maven父工程
test-drive-client/          HTTP契约DTO
test-drive-domain/          纯Java领域规则与端口
test-drive-app/             用例、授权与事务编排
test-drive-infrastructure/  仓储、SQL/DO与技术适配
test-drive-adapter/         HTTP、安全与调度入口
test-drive-start/           装配、配置、迁移与集成测试
.agents/skills/             后端开发、DDD、单测与审核技能
specs/001-test-drive/       本后端的Spec、计划与任务
```

固定Shanghai时区、整点一小时、名额制；手机号未验证，驾照线下核验。P1改约、真实短信、VIN/人员调度不在范围内。生产使用prod、独立数据库与同源HTTPS反向代理；prod不装配演示初始化，Cookie强制Secure。本次没有公网部署或生产负载测试。

分仓前的提交历史保留，旧验证记录中的 `backend/`、`frontend/` 路径属于当时布局；当前命令以本README为准。

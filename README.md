# Test Drive · 4S 店预约试驾

Vue 3 + TypeScript + Java 21 + Spring Boot 3.5.4 + MySQL，后端为六模块 COLA 单体。P0 已实现客户预约与门店处理闭环：注册登录、门店/车型/时段、创建幂等、撞期检查、确认/取消/拒绝/完成/未到店、自动过期、资源管理与概览。

设计入口：[需求](docs/requirements.md)、[架构](docs/architecture.md)、[Spec 与任务](specs/001-test-drive/tasks.md)、[HTTP 契约](docs/api.md)。实际验证和限制见[验证记录](docs/verification.md)；演示步骤见[演示指南](docs/demo.md)。

## 环境

- JDK 21、Maven 3.9+；Node.js 20.19+ 或 22.12+、npm。
- MySQL 8.0.16+，开发库 `test_drive`、独立测试库 `test_drive_test`。
- Windows 初始化脚本使用 PowerShell 7.2+。其他环境可自行建立上述两个空库并配置环境变量。

依赖版本由 POM 和 `package-lock.json` 锁定。默认不需要短信、付费服务、Redis、Docker或外部账户。

## 本地运行

以下命令从仓库根目录运行。先使当前终端的 JAVA_HOME/PATH 指向 JDK 21，node/npm 指向满足要求的版本。

如果本机已有 MySQL 发行目录，可启动项目自己的独立实例（默认端口 13307）：

```powershell
./scripts/Initialize-LocalMySql.ps1 -MySqlHome 'D:\develop\mysql-8.0.34-winx64'
```

脚本仅初始化本项目 `.artifacts/mysql-data`，不操作系统服务或其他 MySQL 数据目录。随机数据库和演示密码写入 Git 忽略的 `config/application-local.properties`。已有配置或非空数据目录不会被覆盖；已有配置时脚本只提示，不会重启数据库。重新开机后，可使用同一发行目录的 mysqld，以该数据目录、127.0.0.1:13307、UTC 时区启动。

也可使用自备数据库。给应用账户授予开发库和隔离测试库的建表/读写权限，按 `.env.example` 设置 `APP_DATABASE_*`、`APP_TEST_DATABASE_*`；开发演示再设置 `APP_DEMO_ENABLED=true` 和长度至少12的 `APP_DEMO_PASSWORD`。根 `.env` 供 Compose 使用，Spring不会自动读取它；环境变量或上述本地 properties 才是应用配置来源。`compose.yaml` 是可选的开发库入口，本机未验证 Docker 路径，也不会自动建立测试库。

完整验证、构建和启动：

```powershell
./scripts/Verify.ps1 -MySql
java -jar backend/test-drive-start/target/test-drive-start-0.1.0.jar
```

若本机默认 Java/Node 太旧，可给验证脚本传入 `-JdkHome`、`-NodeExecutable`、`-NpmCli`（npm-cli.js绝对路径），无须修改全局安装。执行构建前先停止本项目运行中的 JAR；Windows 会锁定正在运行的文件。

另开终端启动前端：

```powershell
cd frontend
npm ci
npm run dev
```

打开 [客户页面](http://127.0.0.1:5173/)。管理区为 `/admin`，客户与管理员共用登录页。Vite 将 `/api` 转发到 `127.0.0.1:8080`；后端健康地址为 `/actuator/health`。

dev 显式开启演示初始化后提供 `customer-demo`、`admin-nanjing`、`admin-shanghai`，密码取本地 `app.demo.password` / `APP_DEMO_PASSWORD`。演示门店/地址/车型为虚构资源；重复启动补齐未来14天时段，保留已有密码、关闭状态、容量和预约。客户也可自行注册，不接受注册管理员或指定门店。

## 验证与打包

`Verify.ps1 -MySql` 执行后端汇总 verify、前端 npm ci/类型检查/生产构建及差异检查；集成测试必须连接显式配置、名称以 `_test` 结尾的隔离库。未传 `-MySql` 时数据库测试可能跳过，不能据此认为完整验收通过。

底层命令也可分别运行：

```powershell
mvn -f backend/pom.xml -pl test-drive-start -am verify -B -ntp
cd frontend
npm run build
```

源码包从根目录生成：

```powershell
./scripts/Package-Source.ps1
```

输出 `.artifacts/test-drive-system-source.zip` 和 SHA-256，包含源码、锁文件、迁移、文档、Spec 与技能；排除本地凭据、数据库、`.git`、node_modules、target、dist 和运行记录。打包脚本要求 Git 工作区，包内根目录为 `test-drive-system/`。

## 工程与协作

```text
backend/       client、domain、app、infrastructure、adapter、start 六个 Maven 模块
frontend/      客户与门店两套 Vue 布局、类型化 API 与路由
docs/          需求、架构、API、演示、验证和每轮审核记录
specs/         P0 场景、实施计划和完成证据
.agents/       开发、DDD/COLA、单测、code review 技能
scripts/       本地数据库初始化、验证、源码打包
```

修改前读 [AGENTS.md](AGENTS.md)。每轮交付和 commit 前使用 OCR delegate 技能解析文件/规则并逐文件审核，流程见[技能说明](docs/skills.md)。业务规则留在纯 Java domain，app 用本地事务组织账户→门店车型→时段→预约锁序，Mapper/SQL/DO 仅在 infrastructure。

## 当前边界

固定 Asia/Shanghai、整点一小时、容量名额制；手机号未验证，驾照由线下核验。P1 改约、真实短信、VIN/人员调度不在本次范围。完成与未到店由服务端真实时间守卫，演示不会开放修改服务器时钟的后门。

生产启动使用 `--spring.profiles.active=prod` 并提供独立数据库配置；prod 不装配演示初始化，Cookie 强制 Secure。部署需同源 HTTPS 反向代理（前端历史路由回退到 index.html，`/api` 代理到 Java）；本次未执行公网部署或生产负载测试。

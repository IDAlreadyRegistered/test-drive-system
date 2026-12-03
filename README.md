# Test Drive · 4S 店预约试驾

Vue 3 + Java 21 + Spring Boot 3.5.4 的前后端分离系统，后端采用六模块 COLA。当前完成工程骨架，预约、身份、数据库迁移及演示数据将在后续实施阶段建立。

## 工程结构

```text
backend/       Maven父工程，client/domain/app/infrastructure/adapter/start六模块
frontend/      Vue 3、TypeScript、Vite、Vue Router、Element Plus
docs/          需求、架构、技能与验证记录
specs/         P0实施计划、任务与验收场景
.agents/       项目开发、DDD、单测与审核技能
```

开发前阅读 [AGENTS.md](AGENTS.md)。设计见[需求](docs/requirements.md)、[架构](docs/architecture.md)与[任务清单](specs/001-test-drive/tasks.md)。每轮交付前使用code review技能，流程见[技能说明](docs/skills.md)。

## 环境

- JDK 21、Maven 3.9+。
- Node.js 20.19+或22.12+（建议使用当前维护版本），npm；前端设置engine-strict，旧版Node会明确报错。
- 当前skeleton模式不需要MySQL或Docker。后续dev/test使用独立MySQL，不能用骨架启动测试替代数据库验证。

工具版本选择的上游依据：[Spring Boot](https://docs.spring.io/spring-boot/3.5/system-requirements.html)、[Vite](https://vite.dev/guide/)、[MyBatis-Plus](https://baomidou.com/en/getting-started/install/)。实际构建结果与版本记录见[验证记录](docs/verification.md)。

## 构建与启动

从项目根目录执行。请先确保本终端JAVA_HOME/PATH指向JDK 21，以及Node满足上述版本；不必修改系统全局环境。

```powershell
mvn -f backend/pom.xml -pl test-drive-start -am clean verify
java -jar backend/test-drive-start/target/test-drive-start-0.1.0.jar --spring.profiles.active=skeleton
```

另一个终端启动前端：

```powershell
cd frontend
npm ci
npm run dev
```

访问 [客户页面](http://127.0.0.1:5173/)与[管理骨架](http://127.0.0.1:5173/admin)。Vite将`/api`代理到`127.0.0.1:8080`。前端生产构建：

```powershell
cd frontend
npm run build
```

骨架后端仅公开`GET /api/v1/system/info`和`GET /actuator/health`。其他入口默认拒绝，尚无登录账号和管理业务接口。管理骨架是公开的空布局，不包含业务数据或管理权限。

## 数据库准备与后续步骤

`compose.yaml`和`.env.example`仅提供本地MySQL准备配置，默认使用3307避免占用已有3306。安装Docker后可复制`.env.example`为`.env`、填写本地凭据并执行`docker compose up -d mysql`；当前不自动启动或改动机器已有MySQL服务。

Spring不会自动读取根`.env`，dev/test模式需通过进程环境注入APP_DATABASE_*或APP_TEST_DATABASE_*。T004迁移和Session表尚未实现，当前请显式选择skeleton启动，不能把dev配置当作可运营环境。

本轮范围为T001～T003和基础配置预留。下一步是T004数据库迁移、T005幂等演示初始化，再进入身份与浏览用例。

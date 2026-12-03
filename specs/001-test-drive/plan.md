# 后端实施计划

1. 领域/协议：沿系统BR与API维护模型及错误语义；普通改动不机械添加接口或通用框架。
2. 实现：client/domain/app/infrastructure/adapter/start按真实边界演进，所有写入遵守锁序与事务。
3. 验证：根目录执行后端汇总verify；隔离MySQL验证并发/回滚/会话，不依赖相邻前端目录。
4. 联调：运行独立前端消费本API，检查身份、资源选择、预约与门店处理；协议变更同步两仓Spec。
5. 交付：每轮OCR delegate逐文件审核，独立commit/push和后端源码包。

[Spec](spec.md) · [任务](tasks.md) · [后端架构](../../docs/architecture.md)

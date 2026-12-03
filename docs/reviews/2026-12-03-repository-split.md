# 后端分仓审核

基线15f514f，采用本仓open-code-review-delegate：OCR解析workspace文件/规则，当前模型逐文件审核，包含默认排除的Markdown、测试和删除文件。

后端pom/六模块上移根目录，原Vue源码迁往test-drive-web；没有重写后端历史或修改Java、迁移、配置内容。逐文件与原backend路径Git对象比对，原前端在本仓删除前已由独立Git历史/源码比对保全。IDE占用造成直接移动失败，后改用跟踪源码校验迁移；原构建缓存不纳入提交。

检查根pom相对父子模块、配置导入根目录、脚本不依赖Node/相邻前端、AGENTS/技能/Spec职责、当前文档与历史记录的区分。保留HTTP/事务/权限/时间/注释与Override语义。协议改动仍需两仓同步，没有添加跨仓源码引用或通用抽象。

根Verify执行36项0失败/0错误/0跳过，独立前后端启动与登录/取数联调通过。源文件、技能元数据/许可证、链接、配置与凭据排除检查通过；源码包按最终清单复验。不存在本轮未解决的阻断问题。

覆盖：total_files=99，reviewed_files=99，skipped_files=0，coverage_rate=100%。逐文件规则及散列在本机忽略目录.artifacts/split-review，结论只适用于最终本轮文件。历史验证记录不伪装为新根目录测试。

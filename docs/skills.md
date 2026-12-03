# 项目技能与每轮审核

技能随工程保存在 `.agents/skills/`，使用仓库内相对引用，由根AGENTS.md路由。项目技能只描述适用范围和执行规则，验证与审核结果分别记入docs/verification.md和docs/reviews/。

本清单只适用于后端。前端在test-drive-web独立携带Vue开发、前端验证与两种OCR审核技能，不从本仓库加载规范，也不把Java/MySQL技能复制为前端规则。

## 技能清单与来源

| 技能 | 来源 | 使用范围 |
| --- | --- | --- |
| [ddd-cola-development](../.agents/skills/ddd-cola-development/SKILL.md) | 项目DDD/COLA规范，含读模型参考 | DDD/COLA 建模、模块与对象边界 |
| [java-development-guidelines](../.agents/skills/java-development-guidelines/SKILL.md) | 项目专用，参考阿里巴巴Java规范 | Java/Spring/MyBatis/SQL 开发与规范检查 |
| [open-code-review-delegate](../.agents/skills/open-code-review-delegate/SKILL.md) | Alibaba OCR技能，Apache-2.0 | 默认审核：OCR选择文件/解析规则，当前模型实际审核 |
| [open-code-review](../.agents/skills/open-code-review/SKILL.md) | Alibaba OCR技能，Apache-2.0 | 用户选择OCR独立模型管线时使用，需要provider配置 |
| [test-drive-unit-testing](../.agents/skills/test-drive-unit-testing/SKILL.md) | 项目专用，遵循Spec与架构 | 单测、测试范围判断及MySQL集成验证边界 |

参考来源：

- [alibaba/open-code-review](https://github.com/alibaba/open-code-review/tree/03058127e595517ee064db128c3e9711a8714645)：OCR项目与许可证参考；本仓技能以各自SKILL.md为准，两种审核技能目录均附LICENSE。
- [Alibaba Java Coding Guidelines](https://github.com/alibaba/Alibaba-Java-Coding-Guidelines/tree/9ba11055f980d74be520bccdc86b17fc255fc30d)及[P3C](https://github.com/alibaba/p3c/tree/6c59c8c36ecd8722c712d5685b8c3822c1c8b030)：Java命名、异常/日志、数据库与安全规范参考。

项目自编开发与测试技能不标为阿里巴巴官方发布。所有技能随仓库交付，不使用指向个人目录的符号链接。

## 每轮提交的门槛

“每轮提交”覆盖每次交付修改后的文件、创建 Git commit 或更新 PR；不包括没有文件改动的普通问答。文档、Spec、脚本和配置变化也必须经过审核，文档审核侧重正确性、链接、来源、状态与规则一致性。

1. 明确本轮文件集合与需求背景；开发时读取适用开发技能，测试时读取单测技能。
2. 执行适用的构建/验证，按照审核技能预览待审文件并解析规则。
3. 阅读实际差异、必要上下文和规则，对每个文件记录 reviewed 或 skipped 及理由；预览和规则命令本身不等于 review。
4. 核实发现，修复本轮范围内的问题后复测并复审。Critical/High 和影响正确性/权限/一致性的 Medium 未解决时，不标“可提交”。
5. 记录目标范围/快照、模式、覆盖率、发现、修复、复验与未覆盖项。审核后再次编辑的文件需纳入复审；不能沿用旧版本结论。
6. review 不产生自动 commit/push/发信授权。按用户当前授权交付；无需为执行例行审核逐轮再问一次。

默认 delegate 路径：在 Git 根目录调用 `ocr delegate preview --format json --background ...`，对预览文件调用 `ocr delegate rule --format json <paths...>`，再由当前模型逐文件审核实际差异。准确参数和兼容行为以附带技能及已安装 CLI 为准。原生 OCR 模式只在 provider 已配置且需要该模式时使用，不因默认审核而要求用户提供新密钥。

必须同时核对 preview 的 excluded_files 与实际变更清单。当前 CLI 默认会把 Markdown 标为 unsupported_ext，即使规则文件已写 Markdown 规则也不会改变预览过滤；对此类本轮任务文件，显式传给 delegate rule，并由当前模型补充逐文件审核，在报告中单列补充覆盖。不能把默认排除当成用户允许跳过。保密排除或确实不应读取的文件仍按具体原因处理，不借此绕过权限。

在仓库根目录按真实工作区或提交范围审核，未追踪文件按全量新增内容处理。

OCR 缺失时按技能安装；若全局目录不可写，改用当前用户可写的工具目录，不提权。安装失败、预览/规则失败或文件未完成审核时如实记录，不以简单人工浏览替代完整技能流程并声称审核通过。

按技能安装OCR后使用`ocr`命令；delegate模式不要求单独配置LLM provider。

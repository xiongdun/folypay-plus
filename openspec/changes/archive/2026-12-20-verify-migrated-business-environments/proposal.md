# Proposal

## Why

商城、分期联动、风控和外部集成变更均包含真实环境验收，但这些事项分散在不同任务文件中，当前又明确暂不执行真实外部环境。需要建立统一、可追踪的验收与启用门禁，既允许功能变更按离线范围收口，又避免将未执行的 Nacos 发布、供应商联通、灰度或生产检查误记为完成。

## What Changes

- 集中登记现有变更及后续分期 H5、门店工作台、真实支付渠道的环境验收项，保留原变更名称和任务编号。
- 建立开发/测试环境的 Nacos 发布、敏感配置注入、服务启动、数据库和内部远程契约验证清单。
- 建立供应商沙箱、真实浏览器/App WebView、端到端、故障注入、性能、灰度、生产启用和回滚证据要求。
- 按“未执行、阻塞、通过、失败”记录每项结果；只有证据通过的供应商或渠道才可在矩阵中标记为 `ACTIVE`。
- 本变更当前只建立待办验收基线，不执行真实环境，不修改业务功能，不迁移存量数据，也不替代各功能变更的离线测试。

## Capabilities

### New Capabilities

- `integration/verification`: 迁移功能的环境验收证据、供应商启用门禁、生产检查、灰度回滚和跨变更追踪。

### Modified Capabilities

无。既有配置、供应商和回调规格继续定义运行行为，本变更只增加环境验收与启用证据要求。

## Impact

- 追踪文档：`docs/integration/external-api-matrix.md`、各功能变更的 `verification.md` 及本变更的验收记录。
- 环境：开发/测试/生产 Nacos、数据库、Gateway、Auth、mall、credit、risk、resource、SnailJob 和前端运行环境。
- 外部系统：经业务变更实际选择并启用的身份验证、FOAL、支付、消息、OSS 和监控供应商。
- 关联变更：`mall-storefront-mvp`、`mall-installment-linkage`、`implement-risk-decision-platform`、已归档 `migrate-external-integrations`，以及后续 H5、门店和支付变更。

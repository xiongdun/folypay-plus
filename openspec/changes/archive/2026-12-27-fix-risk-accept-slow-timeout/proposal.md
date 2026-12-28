# Proposal

## Why

异步风险决策上线后，credit 仍偶发 `RemoteRiskService.evaluate` 5 秒调用超时并回写技术失败；核查发现 risk 实际已完成异步受理且最终决策为 PASS。受理同步路径对新请求执行了“查询决策、插入决策、查询请求快照、插入请求快照”四次远程数据库往返，慢库单次 SQL 可达数百毫秒，再叠加完整 SQL 日志开销，超过 credit 的 5 秒超时预算。

## What Changes

- 优化 risk 异步受理落库路径：新请求直接按唯一键插入决策主体，冲突时再查询已有决策；新决策直接写入请求快照，不再先查询是否存在，保留重复提交幂等与缺失快照补写能力。
- 将 credit 调用 risk 决策接口的 Dubbo 超时从 5 秒调整为 15 秒，继续关闭自动重试。
- 将 `risk_decision_payload` 等高频证据明细表的成功 SQL 日志加入忽略表，保留异常日志与核心决策/Outbox 日志。
- 增加回归测试覆盖受理落库往返次数、重复提交幂等与 credit Dubbo 超时契约。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `risk/decision`: 在异步受理时延约束中明确新请求以最少同步写库往返固化决策与请求快照，重复提交仍复用同一决策。

## Impact

- 后端：`DecisionApplicationService`、`DubboRiskServiceImpl`、对应风险服务与信贷契约测试。
- 配置：`script/config/nacos/datasource.yml` 的 `mybatis-plus.sql-log.ignore-tables`。
- 无接口契约、表结构或风险决策状态机变更。

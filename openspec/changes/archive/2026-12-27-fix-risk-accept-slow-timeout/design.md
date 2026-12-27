# Design

## Context

`RemoteRiskServiceImpl.evaluate` 委托 `DecisionApplicationService.accept`。当前新请求受理同步执行：

1. `queryByRequest` 查询业务键是否存在；
2. `insertDecision` 插入决策主体，兜底捕获唯一键冲突再查询；
3. `persistAcceptedRequest` 查询 `REQUEST_INPUT` 快照是否存在；
4. 插入请求快照并返回 `PENDING`，随后虚拟线程异步执行决策链。

生产核查中 risk 新版本已生效、异步执行最终 PASS，但 risk 数据库为远程实例，简单 SQL `Consume Time` 约 237-238ms，偶发约 909ms；四次同步往返加连接/提交开销接近或超过 credit 的 5000ms `@DubboReference(timeout = 5000, retries = 0)`。同时全局开启完整 SQL 日志，证据大字段建表/插入日志格式化与输出进一步放大延迟。

## Goals / Non-Goals

**Goals:**
- 首次受理正常路径将同步 SQL 往返从四次减少为两次（插入决策、插入请求快照）。
- 保持现有幂等语义、并发唯一约束、请求快照恢复能力与缺失快照补写能力。
- 提高 credit 受理调用超时容忍度且保持 `retries = 0`，避免风险重复受理副作用。
- 降低高频大字段证据表的成功 SQL 日志开销，不屏蔽异常日志。

**Non-Goals:**
- 不改变风险决策执行链、证据模型、状态机或事件通知协议。
- 不调整数据库表结构、唯一索引或远端数据库网络部署。
- 不改变 `DecisionApplicationService.evaluate` 的同步执行语义，只优化异步受理 `accept`。

## Decisions

1. **受理决策主体采用先插入后冲突回查**
   - 新请求不再先 `queryByRequest`，直接调用 `insertDecision`；成功即继续。
   - 唯一键冲突抛出 `DuplicateKeyException` 时再 `queryByRequest` 取得已有决策，保留原请求指纹校验、重评关联校验和已完成直接返回逻辑。
   - 备选先查后插会继续让所有新请求承担两次往返；先插后查把重复请求的一次失败插入成本转嫁给少数重试场景，换来主路径减半。

2. **请求快照区分新决策与已有决策**
   - `persistAcceptedRequest` 增加“本次是否新建决策”标识：新建决策直接序列化、按存储阈值写入 DB/OSS 并插入 `risk_decision_payload`，捕获唯一键冲突保证并发幂等，不先查询快照存在性。
   - 已有未完成决策仍先查询 `REQUEST_INPUT` 快照，仅在缺失时补写，避免重试受理每次触发重复 OSS 写入或重复插入异常。
   - `accept` 保持非事务方法，捕获唯一键冲突后事务不会被标记回滚；异步调度继续复用现有事务同步/直接提交逻辑。

3. **credit 受理超时调整**
   - `DubboRiskServiceImpl.remoteRiskService` 超时从 5000ms 提升到 15000ms，`retries` 维持 0；异步执行不占用该超时，超时仅覆盖风险受理落库与响应。
   - 更新 `CreditAdminSecurityContractTest` 中允许上限断言为 15000，防止后续无界放大。

4. **高频证据表 SQL 日志忽略**
   - 在共享 `datasource.yml` 的 `mybatis-plus.sql-log.ignore-tables` 增加 `risk_decision_payload`、`risk_decision_feature`、`risk_decision_node`、`risk_decision_rule_hit`、`risk_decision_model`。
   - `SqlLogInterceptor` 仅在成功时跳过忽略表，执行异常仍输出；核心 `risk_decision` 与 `risk_outbox_event` 继续记录。

## Risks / Trade-offs

- [重复请求先插入会产生一次唯一键冲突] → 仅影响重试/并发少数路径，且不改变最终结果；冲突后立即回查已有决策。
- [并发受理大请求可能重复写同 key OSS 对象] → 对象键由 decisionId/attemptNo/payloadType/hash 决定，内容一致且幂等覆盖。
- [调大 Dubbo 超时延长故障请求等待] → 仅受理接口使用该引用，异步执行不阻塞；15 秒与慢库多次往返波动匹配，且不自动重试。
- [忽略证据明细表日志降低单条 SQL 可见性] → 仍保留决策主表、Outbox 与全部异常日志，证据数据可在业务表与证据查询接口核查。

## Migration Plan

1. 发布包含 risk 受理优化与 credit 超时调整的后端版本。
2. 同步更新 Nacos `datasource.yml` 的 SQL 日志忽略表配置并刷新配置。
3. 对已因受理超时回写技术失败的申请，确认 risk 已有最终决策后使用既有“按原请求恢复”或对账任务回写结果。
4. 上线后观察 `RemoteRiskService.evaluate` 调用耗时、`Consume Time` 与申请技术失败数量。

# Tasks

## 1. 优化 risk 异步受理落库

- [x] 1.1 修改 `DecisionApplicationService.accept`：新请求直接插入决策主体，唯一键冲突时回查已有决策；保留请求指纹、重评关联和已完成返回校验
- [x] 1.2 修改 `persistAcceptedRequest`：新建决策直接插入请求快照并幂等捕获冲突，已有决策继续先检查缺失后补写
- [x] 1.3 在 `DecisionApplicationServiceTest` 增加回归测试，验证新请求受理不预查决策/快照且快照可恢复，重复提交复用同一决策且不重复写入快照

## 2. 调整 credit Dubbo 超时契约

- [x] 2.1 将 `DubboRiskServiceImpl.remoteRiskService` 的 `@DubboReference` 超时调整为 15000ms，保持 `retries = 0`
- [x] 2.2 更新 `CreditAdminSecurityContractTest` 的 Dubbo 超时上限断言并验证通过

## 3. 抑制高频证据表 SQL 日志开销

- [x] 3.1 在 `script/config/nacos/datasource.yml` 的 `ignore-tables` 增加风险证据明细表，保留异常日志与核心决策/Outbox 日志
- [x] 3.2 检查 SQL 日志忽略表匹配行为及配置格式

## 4. 验证与归档

- [x] 4.1 运行 `folypay-risk` 与 `folypay-credit` 相关回归测试并确认通过
- [x] 4.2 运行 OpenSpec 严格校验并归档变更、同步主规格

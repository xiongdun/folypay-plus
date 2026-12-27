# Spec Delta

## ADDED Requirements

### Requirement: 额度调整决策固定离线数据版本
系统 SHALL 在构造 `LIMIT_ADJUST` 场景的风险决策请求时，在请求上下文快照顶层写入固定的 `offlineDataVersion`，使其与授信、用信场景一样能够通过启用策略的版本解析。

#### Scenario: 额度调整请求进入启用策略
- **WHEN** 信贷服务构造额度调整决策请求并提交给已启用 `LIMIT_ADJUST` 策略的风险服务
- **THEN** 请求上下文快照包含非空的 `offlineDataVersion`
- **THEN** 版本解析使用该固定离线数据版本并返回确定性的策略版本会话

#### Scenario: 缺少合同或额度上下文仍被拒绝
- **WHEN** 构造额度调整请求时合同为空、额度账户为空或合同与额度账户归属不一致
- **THEN** 系统继续拒绝构造请求，不因补充离线数据版本而放宽上下文校验

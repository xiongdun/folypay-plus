# Spec Delta

## ADDED Requirements

### Requirement: 生产候选模型受控编排
系统 SHALL 以草稿或候选版本创建反欺诈评分卡和授信申请评分卡，MUST NOT 在缺少真实独立验证、审批和部署证据时将其作为在线冠军或自动放行依据。

#### Scenario: 创建反欺诈评分卡候选
- **WHEN** 初始化反欺诈候选方案
- **THEN** 系统创建或复用独立的 `FRAUD_SCORE_CARD V1`、冻结变量集和验证草稿，不修改授信冠军模型

#### Scenario: 验证未通过
- **WHEN** 候选模型的跨时间、区分度、稳定性、校准、可解释性或公平性验证未通过
- **THEN** 系统阻止模型部署和策略发布

### Requirement: 模型生产证据不可伪造
模型训练范围、样本量、验证指标、报告、开发人与审批人 SHALL 来自真实调用和已保存证据；缺失或占位证据 MUST 被拒绝。

#### Scenario: 占位验证拒绝发布
- **WHEN** 验证记录仍为 `NOT_RUN`、`INCOMPLETE` 或缺少制品哈希绑定
- **THEN** 系统不将模型标记为已批准或可在线部署

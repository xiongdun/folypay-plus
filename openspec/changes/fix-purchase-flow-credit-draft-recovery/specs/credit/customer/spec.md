# Spec Delta

## ADDED Requirements

### Requirement: 业务档案快照不受 CURP 全局唯一约束
信贷业务档案快照 `credit_customer` SHALL 按申请维度独立创建，不因未填写 CURP 或多笔申请复用同一自然人 CURP 而阻止新申请建档；自然人唯一性由 `customer_info` 的证件号码约束保证。

#### Scenario: 员工草稿未填写 CURP
- **WHEN** 连续为未填写 CURP 的员工侧分期订单创建授信草稿快照
- **THEN** 每笔申请都成功创建独立业务档案快照，不触发唯一键冲突

#### Scenario: 同一客户多次申请
- **WHEN** 同一证件号码客户发起多次授信申请且每次携带相同 CURP
- **THEN** 多笔申请共享同一自然人主档，并各自生成独立业务档案快照

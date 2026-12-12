# credit/loan Specification

## Purpose

管理用信申请、审批、用信合同（借据）与放款，关联授信合同并占用额度，实现额度内支用与放款全链路。

## Requirements

### Requirement: 用信申请
系统 SHALL 支持客户在可用额度内发起用信，记录借款金额、期数、还款方式与执行利率。

#### Scenario: 借款金额超可用额度
- **WHEN** 客户发起的借款金额高于可用额度
- **THEN** 系统拒绝并提示超出可用额度

### Requirement: 用信双状态机
系统 SHALL 区分用信申请的流程状态与业务状态（申请中/已拒绝/待放款/已放款/还款中/已结清/失效）。

#### Scenario: 用信审批通过待放款
- **WHEN** 用信申请审批通过
- **THEN** 流程状态为处理成功，业务状态为待放款

### Requirement: 借据与合同编号分离
系统 SHALL 以 bill_no 作为用信合同的唯一借据编号，并以 contract_no 记录借款合同上的标志编号。

#### Scenario: 生成借据
- **WHEN** 用信合同生成
- **THEN** 系统分配唯一 bill_no 作为借据编号，并记录 contract_no

### Requirement: 授信关联
系统 SHALL 在用信申请、用信合同及相关后续单据上记录 credit_contract_id，贯通授信到借还全链路。

#### Scenario: 按授信合同查询借据
- **WHEN** 按 credit_contract_id 查询
- **THEN** 返回该授信合同下全部用信合同与还款单据

### Requirement: 放款
系统 SHALL 在用信审批通过后触发放款，放款成功后生成借据、占用额度并记录额度流水。

#### Scenario: 放款通道异常
- **WHEN** 放款过程中支付通道异常
- **THEN** 流程状态为处理失败、可重试，不生成借据且不占用额度

### Requirement: 合作方请求流水
系统 SHALL 在用信相关单据上记录 partner_req_no，用于对接合作方 API 的幂等与对账。

#### Scenario: 合作方发起用信
- **WHEN** 合作方通过 API 发起用信并携带请求流水号
- **THEN** 系统记录 partner_req_no，重复流水号按幂等处理

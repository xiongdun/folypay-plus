# credit/collection Specification

## Purpose

管理贷后逾期与催收，记录逾期天数、罚息、催收动作和沟通结果，并保证多渠道催收过程全程可追溯、可审计。

## Requirements

### Requirement: 逾期识别
系统 SHALL 识别到期未还的还款计划，标记逾期并计算逾期天数与罚息。

#### Scenario: 计算逾期天数与罚息
- **WHEN** 还款计划超过到期日未还清
- **THEN** 系统记录逾期天数并按逾期利率累计罚息

### Requirement: 催收记录
系统 SHALL 记录每次催收的催收方式、催收人员、催收结果、承诺还款日与催收内容。

#### Scenario: 登记催收
- **WHEN** 催收人员对逾期客户完成一次催收
- **THEN** 系统保存催收方式、人员、结果、承诺还款日与内容

### Requirement: 催收追溯
系统 SHALL 支持催收附件（通话录音、聊天截图）与下次跟进时间，形成可追溯的催收时间线。

#### Scenario: 查看催收时间线
- **WHEN** 查询某逾期借据的催收历史
- **THEN** 系统按时间返回全部催收记录及其附件与跟进安排

### Requirement: 多渠道催收
系统 SHALL 支持 SMS、电话、WhatsApp、邮件等催收方式，以适配墨西哥市场催收习惯。

#### Scenario: WhatsApp催收
- **WHEN** 催收人员通过 WhatsApp 对逾期客户发起催收
- **THEN** 系统记录催收方式为 WhatsApp 并留存催收内容

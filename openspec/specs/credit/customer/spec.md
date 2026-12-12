# credit/customer Specification

## Purpose

管理墨西哥个人信贷客户的进件、KYC 与状态，覆盖墨西哥证件体系、地址结构、银行账号与反欺诈要素，并保证敏感信息安全。

## Requirements

### Requirement: 客户档案与墨西哥证件
系统 SHALL 记录客户 CURP、RFC、INE 等墨西哥证件，并对主证件 CURP 做唯一性校验。

#### Scenario: 重复CURP进件
- **WHEN** 使用已存在的 CURP 进行客户进件
- **THEN** 系统拒绝并提示该证件已存在

### Requirement: 墨西哥地址与联系方式
系统 SHALL 记录客户的州、市、社区、邮编、街道等墨西哥地址结构，以及带 +52 国家码的手机号。

#### Scenario: 记录客户地址与手机号
- **WHEN** 进件时录入州/市/社区/邮编/街道与 +52 手机号
- **THEN** 系统完整保存地址结构与手机号

### Requirement: 银行账号
系统 SHALL 记录客户 CLABE 银行标准账号用于放款与扣款，并校验其 18 位格式。

#### Scenario: CLABE格式非法
- **WHEN** 录入的 CLABE 非 18 位
- **THEN** 系统拒绝并提示 CLABE 格式错误

### Requirement: KYC流程与客户状态
系统 SHALL 区分 KYC 流程状态（待认证/认证中/认证成功/认证失败）与客户业务状态（潜在/正常/冻结/黑名单/注销），认证通过后客户转为正常。

#### Scenario: KYC认证通过
- **WHEN** 客户 KYC 认证流程处理成功
- **THEN** 客户业务状态转为正常，可发起授信申请

### Requirement: 反欺诈要素
系统 SHALL 记录客户的设备指纹、进件渠道与注册 IP，供反欺诈与风控使用。

#### Scenario: 进件记录反欺诈要素
- **WHEN** 客户通过 App 进件
- **THEN** 系统记录设备指纹、进件渠道与注册 IP

### Requirement: 敏感信息保护
系统 SHALL 对证件号、手机号、银行账号等敏感信息加密存储并脱敏展示。

#### Scenario: 查询客户详情
- **WHEN** 查询客户详情
- **THEN** 证件号、手机号、CLABE 以脱敏形式展示

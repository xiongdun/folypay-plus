# Spec Delta

## ADDED Requirements

### Requirement: 反欺诈变量集幂等初始化入口
系统 SHALL 提供受 `risk:variable:publish` 权限保护的管理接口，幂等创建反欺诈变量定义、V1 版本和冻结变量集；重复调用不得产生重复变量、版本或变量集，且不得覆盖已冻结的发布制品。

#### Scenario: 首次调用初始化反欺诈资产
- **WHEN** 具备 `risk:variable:publish` 权限的管理员调用反欺诈变量初始化接口
- **THEN** 系统创建或补齐反欺诈变量定义与版本，发布冻结变量集并返回变量集 ID 与制品哈希

#### Scenario: 重复调用保持幂等
- **WHEN** 管理员对同一环境重复调用反欺诈变量初始化接口
- **THEN** 系统返回同一变量集 ID，变量、版本和变量集条目数量不变

#### Scenario: 无权限或匿名调用被拒绝
- **WHEN** 匿名用户或缺少 `risk:variable:publish` 权限的用户调用该接口
- **THEN** 系统在进入初始化服务前拒绝请求

# Design

## Context

现有 `FraudVariableInitializationService`、`CoreVariableInitializationService` 和 `FirstBatchCreditAdmissionProvisioningService` 通过多表逐条写入完成编排。后两者会被首批准入流程复用；目录规模为 61 个反欺诈变量和 16 个核心变量。远程数据库下全流程耗时较长。

## Goals / Non-Goals

**Goals:**

- 保证单次初始化异常时回滚。
- 允许仅准备核心变量数据契约。
- 使操作员可以查询目录是否初始化以及验证覆盖情况。

**Non-Goals:**

- 不引入新的任务调度表或工作流引擎。
- 不修改既有目录内容、阈值、模型或策略定义。
- 不自动将 `NOT_RUN` 变量标为验证通过。

## Decisions

### 声明式事务

在三个公开编排入口上使用 `@Transactional(rollbackFor = Exception.class)`。内部发布服务沿用现有事务传播加入同一事务。客户端超时只终止连接，不会提交部分数据库写入。生成 ID 的幂等复用逻辑保持不变。

### 独立核心变量命令

在既有 provisioning 控制器增加 `POST /provisioning/core-variables/initialize`，复用 `CoreVariableInitializationService.initialize()`，不创建新的初始化实现。权限沿用 `risk:variable:publish`，并继续使用防重提交与操作日志。

### 状态快照而非写入型任务表

状态查询根据目录常量期望数量和现有表实时计算，避免增加运维表。状态字段使用 `catalogInitialized`、`publishedVersions`、`validationPassedVersions` 和 `setsPublished`，避免把“发布”表述为“生产验证通过”。

## Risks / Trade-offs

- [长事务持有数据库锁] → 初始化是低频运维命令并保持幂等；客户端应依据状态接口判断完成情况，失败后可安全重试。
- [状态基于目录常量] → 目录变更时测试确保期望数量同步，查询不到额外手工变量。

## Migration Plan

无数据库迁移。部署后旧初始化接口行为保持兼容，新增独立核心初始化和状态查询接口。

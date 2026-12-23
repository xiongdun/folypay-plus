# Proposal

## Why

`folypay-credit` 已有较多后端能力，但 `plus-ui` 尚无 credit API 和页面，运营无法完成产品配置、进件处理、授信/额度管理、借据还款、催收及审计闭环。需要按新项目权限和领域状态机补管理端，而不是迁移旧 React 后台或直接暴露内部 Entity 和状态更新接口。

## What Changes

- 新增 `plus-ui/src/api/credit/**` 与 `plus-ui/src/views/credit/**`，建立获客进件与授信、借据还款与催收两类运营工作区。
- 实现产品、客户、进件、风险摘要、授信合同、额度账户/流水、审批及全链路审计的列表、详情和批准操作。
- 实现用信申请、借据、放款状态、还款计划/申请/核销、逾期、催收记录/附件/时间线及支付差异入口。
- 补充运营查询、详情聚合和必要命令接口，统一分页、字典、日期范围、脱敏、数据权限、操作日志、防重和并发版本校验。
- 对审批、额度调整、人工恢复和催收等动作使用独立权限及必要双人复核，所有写操作调用既有领域服务，不提供普通“强制改状态”能力。
- 复用现有 risk 决策、复审、预警页面，通过关联编号跳转和授权摘要嵌入，不复制风险管理后台。
- 本变更不实现旧财务总账、通用报表、电销、营销、优惠券、多地区平台构建、真实供应商联通或存量数据迁移。

## Capabilities

### New Capabilities

- `credit/origination-operations`: 产品、客户、进件、授信、额度、审批与获客授信审计的运营工作能力。
- `credit/servicing-operations`: 用信、借据、放款、还款、核销、逾期、催收和贷后审计的运营工作能力。

### Modified Capabilities

无。既有 credit/risk 领域规格继续拥有业务规则，本变更只增加运营可观察行为和受控命令，不改变核心状态机。

## Impact

- 前端：`plus-ui/src/api/credit/**`、`plus-ui/src/views/credit/**`、路由菜单、字典、权限指令、组件与 TypeScript 类型。
- 后端：`folypay-credit` 管理查询/详情/命令接口，必要时复用 `folypay-api-risk/mall/resource` 的授权摘要，不跨库查询。
- 数据与配置：菜单、角色权限、字典和必要的查询索引；不重写既有信贷业务表。
- 外部与公共能力：resource 文件/通知仅作受控支撑，真实支付和身份供应商仍由各自变更验收。
- 依赖：`implement-risk-decision-platform` 的在线主链与审计纠偏、`mall-installment-linkage` 的编号闭环，以及真实支付变更提供的待核销/差异状态。

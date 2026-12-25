# Tasks

## 1. 信贷侧归属解析与借据摘要

- [x] 1.1 在信贷侧复用/提取商城用户到信贷客户的归属解析逻辑，并接入 `getRepaymentPlan` 与 `InstallmentPaymentServiceImpl.start` 的还款分支；验证版本化订单可返回还款计划并创建还款申请，首付分支仍使用商城用户 ID，跨客户请求被拒绝
- [x] 1.2 扩展 `RemoteRepayPlanVo` 并填充真实借据摘要（本金、期数、年利率、还款方式、放款时间、总利息、总税费、总应还），借据未生成时保持空摘要；验证字段映射与未放款场景测试通过
- [x] 1.3 补充信贷侧回归测试（还款计划归属映射、发起还款归属、跨客户拒绝、借据摘要），验证 `folypay-credit` 相关测试通过

## 2. 商城侧版本化旅程投影与还款响应

- [x] 2.1 调整 `AppInstallmentJourneyServiceImpl.getJourney` 对带 `purchaseProcessId` 的 `REPAYING`/`COMPLETED` 订单返回 `REPAYMENT`/`COMPLETED` 步骤及 `VIEW_REPAYMENT`、`START_REPAYMENT`（有借据时）动作，放款前状态保持原投影；验证对应单测覆盖各状态
- [x] 2.2 扩展 `AppRepayPlanVo` 并映射信贷借据摘要字段，保持未放款与订单/借据状态冲突校验；验证商城还款计划映射与冲突测试通过
- [x] 2.3 运行 `folypay-mall` 相关回归测试，验证版本化旅程投影、还款计划、现有旧订单行为均通过

## 3. 前端借据还款视图与无循环路由

- [x] 3.1 更新 `installmentEntryTarget`：有 `processNo` 的 `REPAYING`/`COMPLETED` 订单进入 `ShopInstallmentEntry`，其他阶段保持授信页或流程页；验证路由单测覆盖所有状态且 `REPAYING` 不再返回流程页
- [x] 3.2 调整 `journey.vue` 的流程订单重定向逻辑，使 `REPAYMENT`/`COMPLETED` 留在借据与还款页，放款前才跳回流程页；验证页面测试覆盖无自动回跳
- [x] 3.3 在流程详情页 `REPAYING`/`COMPLETED` 增加“查看借据与还款计划”入口，并在“我的分期”列表项显示阶段匹配的操作提示与箭头；验证页面测试覆盖入口可达与列表展示
- [x] 3.4 扩展前端还款计划类型和 `ProgressPanel` 借据信息区块，复用现有还款计划、还款表单与还款记录；验证组件/页面测试覆盖借据摘要、还款计划与多语言回退
- [x] 3.5 运行 `plus-ui` 商城相关 vitest 测试，验证路由防循环、借据展示与现有分期旅程测试全部通过

## 4. 集成验证

- [ ] 4.1 联动验证版本化订单从“我的分期”列表进入还款页、查看真实借据与还款计划、发起还款及查询恢复的完整链路，确认列表/流程/还款页之间不存在自动循环跳转

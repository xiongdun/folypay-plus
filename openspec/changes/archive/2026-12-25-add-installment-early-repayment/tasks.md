# Tasks

## 1. 后端提前结清意图与校验

- [x] 1.1 在 `AppInstallmentPaymentBo` 与 `RemoteInstallmentPaymentBo` 增加可选 `earlySettlement` 字段，并在商城 `AppInstallmentJourneyServiceImpl.startRepayment` 透传到信贷请求
- [x] 1.2 在 `InstallmentPaymentServiceImpl` 实现提前结清分支：拒绝指定期次和复用既有还款申请，按当前全部未还计划计算权威金额，校验客户端金额漂移和无可还计划，创建 `EARLY_SETTLEMENT` 申请并保留 `periodNo=null`
- [x] 1.3 补充信贷与商城单元测试，覆盖权威金额创建、金额漂移拒绝、期次互斥、无可还计划及商城字段透传

## 2. H5 提前还款入口与确认

- [x] 2.1 在 `presentation.ts` 增加复用 `isPeriodPayable` 的未还合计辅助方法，并在前端类型与 store 中支持 `earlySettlement` 校验、幂等签名和命令字段
- [x] 2.2 在 `PaymentPanel.vue` 还款操作区增加“提前还款”按钮、状态门禁和确认弹窗，展示全部未还合计与渠道，确认后发起一次性结清并刷新旅程与还款计划
- [x] 2.3 补充 es/en/zh 三语言文案并保持键完全对齐

## 3. 前端测试与验证

- [x] 3.1 补充前端 store、presentation 与 PaymentPanel 静态契约测试，覆盖提前结清请求字段/幂等签名、期次互斥校验、未还合计计算、按钮与确认弹窗门禁
- [x] 3.2 运行 `folypay-credit` 与 `folypay-mall` 相关测试、`plus-ui` 相关测试与类型检查，验证通过
- [x] 3.3 运行 `openspec validate add-installment-early-repayment --strict`，验证变更工件通过严格校验

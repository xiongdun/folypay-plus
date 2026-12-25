# Tasks

## 1. 数据模型与数据库脚本

- [x] 1.1 在 `credit_payment_order` 表结构及 `CreditPaymentOrder` 实体中增加 `manual_review_status`、`manual_reviewed_by`、`manual_reviewed_time`、`manual_review_reason` 字段，并更新 MySQL/PostgreSQL/Oracle 完整 schema；用 SQL 语法检查及字段检索验证三个完整 schema 均包含新增列
- [x] 1.2 新增当前环境可执行的 MySQL 增量脚本与回滚脚本（如 `script/sql/legacy/ry-credit-payment-manual-review.sql` 及 rollback）；在 H2/MySQL 兼容环境执行增量脚本验证新增列默认值为 `NONE` 且可重复检查

## 2. 信贷人工核对命令

- [x] 2.1 在 `CreditPaymentOrderVo` 暴露人工核对字段，并在支付应用服务/管理端服务实现人工核对解除阻塞逻辑：仅允许 `REPAYMENT`、渠道最终成功、本地入账未完成且未 `POSTED` 的支付；必填原因、记录操作人/时间、状态置 `RESOLVED`，不改渠道状态、`localPostingStatus`、`postingError`、还款计划、额度、借据或还款申请
- [x] 2.2 新增管理端人工核对接口并复用 `credit:payment:recon:review` 权限、`@Log` 与 `CreditAdminCommandExecutor` 幂等；验证相同 requestId 重放返回首次结果，非法支付类型/状态与已入账支付被拒绝且不写入任何变更
- [x] 2.3 补充信贷单元/集成测试覆盖人工核对成功、非法状态拒绝、幂等、并发/已 `POSTED` 拒绝，以及核销流水/计划/额度/借据完全未变化；运行对应 Maven 测试通过

## 3. 商城与 H5 字段透传

- [x] 3.1 在 `RemoteInstallmentPaymentVo`、`AppInstallmentPaymentVo` 和商城 `toPaymentVo` 映射中透传 `manualReviewStatus` 与 `manualReviewReason`；补充商城映射/接口测试验证人工核对字段和原失败字段同时返回
- [x] 3.2 在 H5 `InstallmentPayment` 类型与支付展示中接入人工核对状态/原因；验证前端类型检查通过且支付卡片仍展示原入账失败与人工核对说明

## 4. H5 提前还款门禁

- [x] 4.1 调整 `hasUnsettledRepaymentPayment` 判断：仅对 `manualReviewStatus=RESOLVED` 且渠道最终成功的支付解除阻塞，仍需阻塞其他非终态与未入账支付；补充 `payment-view.spec.ts` 覆盖已人工核对放行、未人工核对继续阻塞、仍展示原失败状态
- [x] 4.2 补充中文/英文/西班牙文人工核对说明文案并验证 i18n key 一致；运行 H5 分期测试与 `vue-tsc --noEmit` 通过

## 5. 后管支付运营与还款详情展示

- [x] 5.1 在支付运营列表/详情增加人工核对状态、操作人、时间、原因展示与“人工核对解除阻塞”按钮（填写原因确认、操作后回查列表与详情）；仅在符合条件时展示，补充页面静态与交互契约测试
- [x] 5.2 在还款详情支付流水表格展示人工核对状态与原因，保留本地入账失败摘要、查单恢复与重试本地联动；补充 `creditPages.spec.ts` 验证后管页面可区分人工核对与实际入账/核销成功

## 6. 集成验证

- [x] 6.1 运行后端相关 Maven 测试、前端信用管理/分期测试与 `vue-tsc --noEmit`，全部通过；按测试数据场景验证存在本地入账失败的还款支付在人工核对后 H5 提前还款门禁恢复且账务数据无变化

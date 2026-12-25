# Proposal

## Why

还款渠道最终成功后，`markDeducted` 通过独立事务提交“扣款成功、待核销”事实，而 `verify` 加入外层支付联动事务。外层事务在读取支付单时已经建立 MySQL 默认 `REPEATABLE READ` 快照，因此 `verify` 重新读取还款申请时仍看到提交前的 `PENDING`，抛出“扣款未成功,不允许核销”，导致期次、借据、还款流水和额度全部回滚，支付单被标记为 `FAILED`。现场表现为后管显示“扣款流程成功/待核销”、H5 显示“入账失败”、还款计划和借据详情不变。

同时，核销查询忽略还款申请指定的期次，可能把选择后续期次的金额冲抵到更早的未还期次；后管还款详情和借据详情也没有展示支付单的 `postingError`，定位困难。

## What Changes

- 核销读取还款申请时使用锁定当前读，确保在独立提交扣款事实后能看到最新状态，并串行化同一还款申请的并发/重复核销，避免重复冲销、重复流水和额度恢复。
- 指定期次的还款申请只核销所选期次，并在发起还款时校验金额不超过该期剩余应还；核销时若待还计划不足以完整冲销申请金额，整笔拒绝而不是静默丢弃差额。
- 保留“扣款成功事实独立提交、核销失败整体回滚”的语义：真实核销失败时仍保留 `SUCCESS / TO_VERIFY` 与 `localPostingStatus=FAILED`，可经原支付交易恢复且不重复扣款。
- 补充本地联动失败日志的脱敏错误摘要，并在后管还款详情、借据详情的支付交易中展示 `postingError`，便于运营定位与恢复。
- 增加可复现事务可见性、指定期次核销、超额拒绝与创建还款金额边界的回归测试。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `credit/repayment`: 明确指定期次核销边界、核销读取最新扣款事实和并发幂等要求。
- `credit/servicing-operations`: 明确后管还款/借据详情展示本地联动错误摘要的要求。

## Impact

- 信贷后端：`RepayApplyMapper`、`RepaymentPostingService`、`InstallmentPaymentServiceImpl`、`PaymentApplicationServiceImpl` 及对应测试。
- 管理端前端：`plus-ui/src/views/credit/loan/detail.vue`、`plus-ui/src/views/credit/repayment/index.vue` 与静态页面契约测试。
- 无数据库表结构变更、无接口路径变更、无还款渠道行为变更。

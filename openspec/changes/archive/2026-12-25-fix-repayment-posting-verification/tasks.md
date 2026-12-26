# Tasks

## 1. 核销事务可见性与并发幂等

- [x] 1.1 在 `RepayApplyMapper` 增加锁定当前读方法并在 `RepaymentPostingService.verify` 中使用，验证读取到 `markDeducted` 独立提交后的 `SUCCESS / TO_VERIFY` 状态且重复核销幂等
- [x] 1.2 新增 H2 事务回归测试覆盖扣款事实独立提交后的核销完成与重复核销幂等，并增加锁定当前读调用契约测试防止回退到普通快照读

## 2. 指定期次核销边界

- [x] 2.1 在 `RepaymentPostingService.verify` 按 `repay_apply.period_no` 过滤待核销计划，并校验核销结果完整覆盖申请金额；验证指定期次不冲抵其他期次且超额时整体回滚
- [x] 2.2 在 `InstallmentPaymentServiceImpl.createRepaymentApply` 校验指定期次还款金额不超过该期剩余应还；验证超额请求被拒绝且不创建支付交易
- [x] 2.3 补充指定期次核销、跨期隔离与金额边界的回归测试并验证通过

## 3. 失败摘要可观测性

- [x] 3.1 在 `PaymentApplicationServiceImpl.attemptPosting` 告警日志中记录既有 `PaymentPrivacy` 脱敏摘要，保留 `postingError` 持久化路径并验证异常信息已脱敏
- [x] 3.2 在管理端借据详情与还款详情的支付交易表展示 `postingError` 入账错误摘要，借据详情同步纳入同借据还款支付交易；更新页面静态契约测试并验证通过

## 4. 验证

- [x] 4.1 运行 `folypay-credit` 相关测试与 `plus-ui` 管理页相关测试，验证全部通过
- [x] 4.2 运行 `openspec validate fix-repayment-posting-verification --strict`，验证变更工件通过严格校验

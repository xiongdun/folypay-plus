# Design

## Context

- 还款支付渠道最终成功后，`PaymentPostingServiceImpl.processTerminal` 在事务 T1 中先读取支付单并抢占本地联动状态。
- `RepaymentPostingService.markDeducted` 以 `REQUIRES_NEW` 独立提交 T2，将 `repay_apply.process_status` 更新为 `SUCCESS`、`biz_status` 保持 `TO_VERIFY` 并记录渠道流水，保证核销失败不回滚“已扣款”事实。
- 随后 `verify` 加入 T1 并重新查询还款申请。MySQL 默认 `REPEATABLE READ` 下，T1 的普通 `SELECT` 使用此前读取支付单时建立的快照，看不到 T2 已提交的 `SUCCESS`，误判为“扣款未成功,不允许核销”。
- `verify` 当前按借据查询全部未还计划按期次升序冲销，未使用 `repay_apply.period_no`；发起还款时也只校验金额不超过全部未还总额，没有限制指定期次的剩余应还。
- `PaymentApplicationServiceImpl.attemptPosting` 仅记录异常类名，不记录脱敏消息；后管借据详情和还款详情也没有展示支付单 `postingError`。

## Goals / Non-Goals

**Goals:**

- 渠道成功后的自动核销能够读取到已独立提交的扣款事实，首次成功结果直接完成核销并标记 `POSTED`。
- 指定期次的还款只核销所选期次，金额边界在创建还款申请与核销时都得到校验。
- 并发或重复触发同一还款申请的核销只产生一次冲销、一次还款流水、一次额度释放和一次风险事件。
- 核销真实失败时仍保留待核销事实与失败摘要，运营可在还款详情和借据详情看到 `postingError`。

**Non-Goals:**

- 不改变支付渠道适配、扣款请求、渠道查单和支付交易状态机。
- 不改变还款冲抵顺序（费用 -> 罚息 -> 利息 -> 税费 -> 本金）和计息/还款计划生成规则。
- 不改变多期提前结清语义：未指定期次时仍按未还期次顺序冲销；指定期次时只针对该期。
- 不新增接口路径、权限标识或数据库列。

## Decisions

### 1. `verify` 使用锁定当前读获取还款申请

在 `RepayApplyMapper` 增加 `selectByIdForUpdate(Long repayApplyId)`，通过 `SELECT ... FOR UPDATE` 当前读加载还款申请，`RepaymentPostingService.verify` 改为使用该方法。

- 锁定读不受 T1 旧快照影响，能看到 `markDeducted` 在 T2 已提交的 `SUCCESS / TO_VERIFY`。
- 对同一还款申请加行锁后，并发或重复的核销请求串行执行；后进入者读取到 `VERIFIED` 后走幂等返回，不会重复冲销。
- `markDeducted` 继续使用 `REQUIRES_NEW`，保留“扣款事实独立提交、核销失败整体回滚”的既有契约。
- 不把 `processTerminal` 整体改为 `READ_COMMITTED`，避免改变支付域其他事务的隔离语义。

### 2. 指定期次核销边界

- `verify` 查询未还计划时，若 `apply.periodNo != null` 追加 `period = apply.periodNo` 条件；为空时维持原全部未还期次顺序查询。
- 核销链执行后校验 `WriteOffResult.total()` 与 `apply.repayAmount` 相等。若指定期次剩余应还不足以完整冲销申请金额，或没有可核销计划，抛出业务异常并回滚本次核销，不生成部分差额被忽略的还款流水。
- `InstallmentPaymentServiceImpl.createRepaymentApply` 在指定期次时校验还款金额不超过所选期次的 `remainAmount`，避免客户在渠道扣款成功后才发现无法完整核销。
- 未指定期次的提前结清仍使用全部未还总额校验与顺序冲销。

### 3. 失败可观测性

- `PaymentApplicationServiceImpl.attemptPosting` 使用 `PaymentPrivacy.errorMessage` 脱敏后的摘要记录告警日志，仍通过 `markPostingFailed` 保存 `postingError`。
- 后管借据详情支付交易表和还款详情支付流水表增加“入账错误”列，展示 `postingError` 或 `-`；借据详情支付交易查询同步纳入通过 `loanContractId` 关联的还款支付交易，支付运营页面既有详情展示保持不变。
- 客户 H5 继续展示通用“入账失败”提示，不直接暴露内部错误详情。

## Risks / Trade-offs

- [锁定读与 `markDeducted` 独立事务可能产生锁等待] → `verify` 在 `markDeducted` 提交后才加锁；同一还款申请的重复核销串行化，等待时间受核销事务耗时限制。
- [指定期次金额校验过严影响部分还款] → 允许金额小于等于所选期次剩余应还，部分还款仍生成 `PARTIAL` 计划状态；需要跨期或提前结清时客户不选择期次。
- [旧待核销数据金额大于所选期次剩余] → 核销时校验不完整冲销并拒绝，保留待核销事实供运营核对，不静默丢失差额。
- [H2 与 MySQL 隔离行为差异] → H2 回归测试覆盖独立提交后的核销完整链路、期次隔离、超额回滚与重复核销幂等；另以 Mapper 调用契约测试保证核销使用锁定当前读而非普通快照读，MySQL `REPEATABLE READ` 下的当前读语义由 InnoDB 保证。

## Migration Plan

- 无数据库表结构和历史数据迁移。
- 部署后新发起还款支付直接受修复保护；已有 `SUCCESS / TO_VERIFY` 待核销记录可通过既有“核销恢复”或“重试本地联动”完成核销，不会重复扣款。
- 回滚：回退后端代码即可；新增 Mapper 方法与前端展示列均不改变外部契约。

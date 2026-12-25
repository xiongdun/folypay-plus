# Design

## Context

H5 提前还款门禁在 `PaymentPanel.vue` 中遍历 `credit_payment_order` 返回的全部 `REPAYMENT` 支付单：只要存在非失败/未过期且未完成本地入账的支付，就禁用提前还款并展示阻塞提示。渠道最终成功但本地核销失败（如原期次已被另一笔还款结清）的支付会永久阻塞该订单，而后管支付运营页只能继续“重试本地联动”，没有在业务上确认该历史异常后解除客户端阻塞的入口。详细问题见 `proposal.md`。

## Goals / Non-Goals

**Goals:**

- 为授权运营提供针对“渠道最终成功、本地入账未完成”的还款支付的人工核对解除阻塞命令。
- 人工核对结果可审计，原渠道成功、本地入账失败与入账错误摘要全部保留。
- 人工核对状态透传到 H5，仅解除提前还款阻塞判断，不改变任何账务与核销事实。
- 后管支付运营与还款详情可查看人工核对状态和原因。

**Non-Goals:**

- 不实现还款退款、冲正或把重复支付抵扣后续期次。
- 不提供强制核销、强制成功或直接修改 `local_posting_status` / 还款计划 / 额度 / 借据状态的路径。
- 不改变 `RepaymentPostingService` 的顺序冲销、指定期次隔离与核销流水规则。

## Decisions

### 1. 在 `credit_payment_order` 增加显式人工核对字段

新增：

- `manual_review_status`：`NONE`（默认）/`RESOLVED`
- `manual_reviewed_by`：操作人
- `manual_reviewed_time`：核对时间
- `manual_review_reason`：核对原因（脱敏摘要长度限制）

不复用 `remark`，也不把 `local_posting_status` 改成新的终态。原因是 `local_posting_status` 表示真实账务联动结果，人工核对只是解除客户端对历史异常的阻塞，两者语义不同；保留 `FAILED` 与 `posting_error` 才能继续提示退款/抵扣等后续处置。

### 2. 人工核对命令的边界

- 入口：`POST /payment/order/{paymentOrderId}/manual-review`（或等价管理端命令路由，受现有权限体系保护）。
- 权限：复用既有 `credit:payment:recon:review`（支付差异人工核对权限），避免新增菜单权限导致多数据库菜单脚本与角色授权同步成本。
- 前置条件：
  - `payment_type = REPAYMENT`
  - `status = SUCCESS` 且 `final_flag = Y`
  - `local_posting_status` 属于 `PENDING/PROCESSING/FAILED`
  - 尚未 `RESOLVED`（或按业务状态幂等返回当前结果，不覆盖首次核对信息）
- 幂等与并发：复用 `CreditAdminCommandExecutor`，命令类型 `PAYMENT_MANUAL_REVIEW`，`requestId` 幂等；更新前锁定支付单或使用乐观锁，若期间已 `POSTED` 则拒绝人工核对。
- 写操作只更新人工核对字段，并通过 `@Log` 与命令回执记录操作人、时间、原因。

### 3. 状态透传链路

- `CreditPaymentOrder` / `CreditPaymentOrderVo` 增加全部人工核对字段供后管展示与操作。
- `RemotePaymentVo`/`RemoteInstallmentPaymentVo` 增加 `manualReviewStatus` 与 `manualReviewReason`。
- 商城 `AppInstallmentPaymentVo` 与 H5 `InstallmentPayment` 同步增加这两个字段。
- 现有 DTO 映射使用 `BeanUtils.copyProperties` 或逐字段 setter，需补齐商城 `toPaymentVo` 的手工映射。

### 4. H5 门禁语义

`hasUnsettledRepaymentPayment` 对每笔还款支付按以下顺序判断：

1. `status = FAILED` 或已过期 → 忽略。
2. 渠道最终成功且 `manualReviewStatus = RESOLVED` → 不阻塞（但仍展示原有入账失败/人工核对说明）。
3. 渠道最终成功且本地入账未完成 → 阻塞。
4. 其他非终态 → 阻塞。

`needsPaymentPostingRetry` 保持不变，因此人工核对后的支付仍可展示“重试入账”入口，但提前还款按钮不再被其阻塞。

### 5. 后管展示

支付运营订单列表与详情、还款申请详情的支付流水表格展示人工核对状态与原因；仅在符合前置条件时展示“人工核对解除阻塞”动作，点击需填写原因并确认，操作后回查列表和详情。人工核对后的展示必须与“入账失败”并存，不显示为“已入账/已核销”。

### 6. 数据库兼容

更新 MySQL/PostgreSQL/Oracle 完整 schema 中 `credit_payment_order` 定义，并补充当前环境使用的 MySQL 增量脚本与回滚脚本；新增列均有默认值，旧代码/旧数据兼容。

## Risks / Trade-offs

- [人工核对可能被误用来掩盖真实未处理资金] → 保留 `local_posting_status=FAILED` 与 `posting_error`，人工核对必须填写原因并记录操作人/时间；不生成核销流水、不修改任何账务表。
- [运营误操作后将无法撤销人工核对] → 当前只提供解除阻塞标记；后续如需撤销可追加单独受控命令，不覆盖首次审计记录。
- [人工核对与正在执行的本地联动并发] → 更新前校验最新支付单状态（锁或乐观版本），已 `POSTED` 时拒绝或返回当前状态。
- [H5 旧版本未识别人工核对字段] → 新字段可选，旧客户端行为不变；需前端刷新后生效。
- [现有数据库未自动执行 DDL] → 发布步骤显式执行 MySQL 增量脚本，并在迁移文档中注明。

## Migration Plan

1. 在信贷库执行 `credit_payment_order` 增量 `ALTER TABLE`（新增四列，默认 `manual_review_status='NONE'`）。
2. 发布 `folypay-api-credit`、`folypay-credit`、`folypay-mall` 与 `plus-ui`。
3. 对当前阻塞订单 `P2136359950581542914`：授权运营在支付运营页执行“人工核对解除阻塞”并填写原因后，H5 刷新支付记录即可不再被该历史失败支付阻塞提前还款。
4. 回滚代码不会破坏旧数据；如确需回滚表结构，使用对应回滚脚本删除新增列（会丢失人工核对审计信息，仅在确认不需要时执行）。

## Open Questions

无。人工核对后的退款/抵扣属于后续独立业务能力，不在本变更范围。

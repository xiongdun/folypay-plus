# Proposal

## Why

客户完成 KYC 后，授信资料草稿保存、版本正式提交或分期正式资料提交会重新构造客户档案头并 `updateById`，把已有客户的 `process_status`、`biz_status` 覆盖回 `PENDING`、`POTENTIAL`。实际身份核验记录仍为 `PASS`，授信和放款继续通过，导致后管客户快照显示“KYC流程 待处理、客户状态 正常”，并在后续用信审批中可能触发客户状态异常。前端状态标签也未映射身份核验状态 `PASS`，历史快照缺少回刷脚本。

## What Changes

- 更新已有客户快照时只刷新资料字段，保留当前 `processStatus`、`bizStatus`、`kycLevel`、`kycCompletedTime`，覆盖草稿保存、版本正式提交和分期正式资料提交路径。
- 补充 MySQL/PostgreSQL 历史数据回刷脚本：按当前申请全部必需身份验证项有效且均为 `PASS` 的记录，回刷客户快照的 KYC 流程状态，并在业务状态为 `POTENTIAL` 或为空时推进为 `NORMAL`。
- 补齐信用域共享状态标签对 `PASS` 等身份核验状态的中文展示和色调，避免 KYC 通过后页面直接显示原始编码。
- 增加回归测试覆盖已有客户快照保存与正式提交不重置 KYC 状态，以及前端共享状态标签映射。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `credit/customer`: 明确客户快照资料更新不得覆盖已完成的 KYC 流程状态和客户业务状态，并补充按有效 KYC 核验记录回刷历史快照的状态口径。

## Impact

- 后端：`CreditIntakeServiceImpl`、`CreditIntakeServiceImplTest`；SQL 回刷脚本位于 `script/sql/legacy` 与 `script/sql/legacy/postgres`。
- 前端：`plus-ui/src/views/credit/shared/creditBusiness.ts` 与共享状态测试。
- 无远程接口契约、表结构或配置项变更。

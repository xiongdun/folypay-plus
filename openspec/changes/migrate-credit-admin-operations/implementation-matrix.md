# Credit 管理运营页面-接口-权限矩阵

> 本矩阵对应变更 `migrate-credit-admin-operations`。所有管理端请求经网关 `/credit` 前缀转发；下表路径省略网关前缀。新增接口统一挂在 `/admin/**`，不修改既有客户/合作方入口语义。

## 1. 现状核对结论

- `folypay-credit` 已存在产品、客户、进件、授信申请、额度、用信、借据、还款、催收、审计与支付运营后端能力；本变更前前端只有 `/credit/payment` 支付运营页，当前已补齐下列运营页面。
- `plus-ui` 已存在 `/risk/decision`、`/risk/decision/detail/:decisionId`、`/risk/review`、`/risk/alert` 与 `/mall/order` 页面，本变更只通过关联编号跳转和授权摘要引用，不复制 risk/mall 管理端。
- `risk` 使用 `RemoteRiskService.getDecision(sceneCode, requestId)`；credit 的授信/用信风险请求号分别为授信 `applyNo`、用信 `applyNo`（见 `RiskDecisionRequestFactory`）。
- `mall` 当前只对 credit 暴露结果回写；本次新增只读摘要契约 `RemoteMallService.getInstallmentOrderSummary(orderNo)`，不跨库注入 mall Mapper。
- 既有 `PaymentOrderController` / `PaymentReconciliationController` 已提供支付查单恢复、原请求号幂等、对账差异双人复核和审计动作接口，管理端支付页直接复用。
- **不新增通用 Entity/状态更新接口，不新增 `updateStatus`。** 新增写操作只接受专用命令 BO，携带 `requestId`、客户端读取版本 `expectedVersion` 和原因；真正状态迁移仍调用既有领域 Service/Mapper 的事务与状态机。旧 CRUD 路由保留兼容但不在新页面使用，并禁止通过编辑 BO 改状态。

## 2. 页面-接口-权限矩阵

| 页面 / 路由 | 后端接口（省略 `/credit`） | 权限标识 | 说明 |
| --- | --- | --- | --- |
| 产品 `/credit/product` | `GET /admin/product/list`、`GET /admin/product/{productId}` | `credit:product:list`、`credit:product:query` | 产品分页/详情；列表支持编码、类型、状态、日期 |
| 产品新增/编辑 | `POST /admin/product`、`PUT /admin/product` | `credit:product:add`、`credit:product:edit` | 草稿/编辑；服务端校验配置完整性、编码唯一；编辑不接受状态字段 |
| 产品生命周期 | `POST /admin/product/{id}/on-shelf`、`POST /admin/product/{id}/off-shelf`、`POST /admin/product/{id}/archive` | `credit:product:edit`、`credit:product:archive` | 专用命令 BO；校验版本/原因/幂等，仅改产品状态，不删除合同/借据/审计 |
| 客户 `/credit/customer` | `GET /admin/customer/list`、`GET /admin/customer/{snapshotId}` | `credit:customer:list`、`credit:customer:query` | 区分自然人主档与每次申请快照；无权限字段由脱敏处理器隐藏 |
| 客户敏感详情 | `GET /admin/customer/{snapshotId}/sensitive` | `credit:customer:sensitive` | 原始证件/银行账号/影像 URL；独立权限并写访问审计 |
| 进件 `/credit/intake` | `GET /admin/intake/list`、`GET /admin/intake/{applyId}` | `credit:intake:list`、`credit:intake:query` | 分页/详情；返回双状态、报文分区摘要、授权摘要、流程节点与恢复信息 |
| 进件原始报文 | `GET /admin/intake/{applyId}/raw` | `credit:intake:raw` | 独立权限，读取前记录访问审计；普通详情不返回原始报文 |
| 进件恢复 | `POST /admin/intake/{applyId}/recover` | `credit:intake:recover` | 专用 BO；按原申请/原 Outbox 请求号恢复，不新建申请；查询幂等回执 |
| 授信 `/credit/grant` | `GET /admin/grant/list`、`GET /admin/grant/{applyId}` | `credit:grant:apply:list`、`credit:grant:apply:query` | 授信申请+双状态+风险摘要+合同/额度+审批记录+商城摘要 |
| 授信审批 | `POST /admin/grant/{applyId}/approve`、`POST /admin/grant/{applyId}/reject` | `credit:grant:apply:approve` | 专用审批 BO；重复审批返回幂等结果；请求原风险最终通过/拒绝事实 |
| 人工推翻复核 | `POST /admin/grant/{applyId}/override/request`、`POST /admin/grant/reviews/{reviewId}/decide` | `credit:grant:apply:override:request`、`credit:grant:apply:override:review` | 调整风险建议额度/期限/利率走双人复核，申请人与复核人必须不同 |
| 额度 `/credit/line` | `GET /admin/line/list`、`GET /admin/line/{lineId}`、`GET /admin/line/{lineId}/logs` | `credit:grant:line:list`、`credit:grant:line:query` | 总额/已用/可用/冻结快照、version、变更前后流水 |
| 额度命令 | `POST /admin/line/{id}/adjust`、`POST /admin/line/reviews/{reviewId}/decide`、`POST /admin/line/{id}/freeze`、`POST /admin/line/{id}/unfreeze` | `credit:grant:line:adjust:request`、`credit:grant:line:adjust:review`、`credit:grant:line:freeze`、`credit:grant:line:unfreeze` | 专用 BO；调整走双人复核，冻结/解冻校验版本并写状态与额度流水 |
| 用信 `/credit/loan` | `GET /admin/loan/list`、`GET /admin/loan/{loanApplyId}` | `credit:loan:apply:list`、`credit:loan:apply:query` | 用信申请、双状态、授信/商城/风险摘要、借据/放款/支付关联 |
| 用信/放款命令 | `POST /admin/loan/{loanApplyId}/approve`、`POST /admin/loan/{loanApplyId}/disburse`、复用 `POST /payment/order/{id}/recover`、`POST /payment/order/{id}/retry-posting` | `credit:loan:apply:approve`、`credit:loan:apply:disburse`、`credit:payment:order:recover`、`credit:payment:order:retry-posting` | 不提供普通“强制成功”；渠道未知只按原交易查单恢复 |
| 还款 `/credit/repayment` | `GET /admin/repayment/schedule/list`、`/admin/repayment/apply/list`、`/admin/repayment/pending-posting`、`/admin/repayment/apply/{id}`、`/admin/repayment/record/list`、`/admin/repayment/overdue/list` | `credit:repay:schedule:list`、`credit:repay:apply:list`、`credit:repay:apply:query`、`credit:repay:record:list` | 计划各分项、申请双状态、支付流水、待核销与核销明细 |
| 还款命令 | `POST /admin/repayment/apply/{id}/deduct`、`POST /admin/repayment/apply/{id}/verify`、复用 `POST /payment/order/{id}/recover`、`POST /payment/order/{id}/retry-posting` | `credit:repay:apply:deduct`、`credit:repay:apply:verify`、`credit:payment:order:recover`、`credit:payment:order:retry-posting` | 核销命令专用 requestId/版本；复用既有核销事务与统一支付交易，不提供修改金额/强制平账 |
| 支付对账 `/credit/payment` | `GET /payment/order/**`、`GET /payment/recon/**`、`POST /payment/recon/**` | `credit:payment:order:*`、`credit:payment:recon:*` | 已有页面和接口；差异恢复申请/复核双人分离与金额差异禁止强制平账继续生效 |
| 催收 `/credit/collection` | `GET /admin/collection/queue`、`GET /admin/collection/list`、`GET /admin/collection/{loanContractId}` | `credit:collection:list`、`credit:collection:query` | 逾期借据/催收队列、负责人、承诺还款、跟进时间、时间线 |
| 催收领取/分派 | `POST /admin/collection/{loanContractId}/claim`、`POST /admin/collection/{loanContractId}/assign` | `credit:collection:claim`、`credit:collection:assign` | 并发领取按唯一案件+条件更新，只有一个成功；重复请求幂等返回首次归属；主管可按版本分派 |
| 催收跟进/附件 | `POST /admin/collection/{loanContractId}/followup`、`GET /admin/collection/{loanContractId}/attachments/{recordId}` | `credit:collection:add`、`credit:collection:attachment` | 专用跟进 BO；只追加，不覆盖历史；附件读取独立权限并写访问审计 |
| 审计 `/credit/audit` | `GET /admin/audit/timeline/{businessType}/{businessId}` | `credit:audit:trace` | 组合真实节点、审批、状态、额度、支付/核销、催收、合同记录，保留原始时间/来源/关联号 |
| 风险证据 | `GET /admin/audit/risk-evidence/{businessType}/{businessId}`（CREDIT=申请ID，LOAN=用信申请ID）、`GET /admin/audit/risk-action/{actionRequestId}` | `credit:audit:evidence` | 独立敏感权限；risk 不可用返回 `UNAVAILABLE` 局部状态并记录访问审计 |

## 3. 状态与边界检查

| 领域 | 现有主状态 | 新管理端命令只允许的入口 | 禁止项 |
| --- | --- | --- | --- |
| 产品 | `DRAFT` / `ON_SHELF` / `OFF_SHELF` / `ARCHIVED` | 草稿编辑、上架、下架、归档专用命令 | 编辑请求改状态；删除历史产品 |
| 授信 | 流程 `PENDING/PROCESSING/SUCCESS/FAIL`；业务 `APPLYING/REJECTED/EFFECTIVE/EXPIRED/INVALID` | 原领域审批/拒绝；调整风险建议走双人复核 | 技术失败显示成业务拒绝；直接改 `bizStatus` |
| 额度 | `NORMAL/FROZEN/EXPIRED/CLOSED` + `version` | 冻结/解冻/调整专用命令 | 绕过 `version`、重复调整生成第二笔流水 |
| 用信 | 流程双状态 + `TO_DISBURSE/DISBURSED/REPAYING/SETTLED/...` | 原领域审批/放款，支付查单恢复 | 强制成功、重复放款生成第二借据 |
| 还款 | 扣款流程 + `TO_VERIFY/VERIFIED` 等 | 原领域扣款/核销，支付查单恢复 | 强制平账、跳过核销改期次 |
| 催收 | 记录以追加为主，案件领取用 case 表版本 | 领取/追加跟进、受控附件读取 | PUT/DELETE 历史催收；未联通渠道展示供应商成功 |

## 4. 既有领域测试基线

基线命令：`mvn -pl folypay-modules/folypay-credit -am test -DskipTests=false`。

- 首次运行被 Windows 构建目录权限拒绝写入；已用仓库自带诊断命令修复本工作区 `folypay-common-core/target` 权限并验证原始受限写入成功，随后重跑。
- 基线报告（2026-12-20）详见 `verification.md`：基线在改动前存在 `CreditRiskEventFactoryTest.postloanWritesAreTransactionalAndOnlyWriteOffEmitsAfterVerification` 失败，其余已运行用例作为本次回归比较基线；本变更不将该既有失败误记为新增回归。

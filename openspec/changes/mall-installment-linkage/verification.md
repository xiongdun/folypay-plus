# 端到端验证清单（6.2）

对应 `tasks.md` 的 6.2，需真实 MySQL / Nacos / 服务 / 浏览器环境。

## 一、前置准备（一次性）

**1. 执行增量 SQL（三个库）**

| 脚本 | 目标库 | 内容 |
|---|---|---|
| `script/sql/ry-mall-installment.sql` | ry-mall | `mall_order` 加首付/分期金额/期数/授信申请号/授信合同号/借据编号 |
| `script/sql/ry-credit-installment.sql` | ry-credit | `credit_apply` 加首付/商品ID/商品名/商城订单号 |
| `script/sql/ry-mall-installment-menu.sql` | ry-cloud | `mall_pay_type` 字典加「分期」`INSTALLMENT` |

执行后用 `SHOW COLUMNS` 核对字段，字典管理页确认出现「分期」。

**2. 创建分期信贷产品**：在 credit 后台新建并上架一个产品（额度区间 `min/max amount`、期数区间 `min/max term`、年利率、CAT、还款方式），记录其 `productId`。

**3. Nacos 配置**

- `folypay-mall.yml`（或公共配置）加：`mall.installment.product-id: <上一步的 productId>`
- credit 可选：`credit.mall-notify-outbox-batch-size`（默认 100）

**4. SnailJob 后台**：确认/注册作业 `mallNotifyOutboxJob`（与现有 `creditRiskEventOutboxJob` 同组 `folypay_group`），配置调度间隔。

**5. 启动服务**：`gateway`、`auth`、`system`、`credit`、`mall`、`risk`，确认各自健康检查正常。

## 二、后台准备数据

- 商城后台：建两级分类 → 上架商品（含售价、库存、至少一张图）→ 建启用且「支持自提」的门店（含增值税率）。

## 三、端到端主流程

| # | 操作 | 预期 |
|---|---|---|
| 1 | 客户登录后 `POST /mall/app/order`，body `payType=INSTALLMENT`、`downPayment`、`installmentTerm`、`documentType`、`documentNumber`、商品、门店 | 订单创建，`status=PENDING_CREDIT`（待授信），`creditApplyNo` 已回填；`installmentAmount = 总价 − 首付` |
| 2 | 等 risk 完成授信审批（产品配了自动授信生效时）→ Outbox 回调 mall | 订单 `status=CREDIT_APPROVED`（已授信），`creditContractNo` 已记录；credit 侧有授信合同 + 额度账户 |
| 3 | 商城后台 `POST /mall/order/deliver/{orderId}`（权限 `mall:order:complete`） | mall 调 credit `applyLoan` 用信放款，订单 `status=REPAYING`（还款中），`billNo` 已记录；credit 侧生成借据 + 还款计划 |

## 四、贯通与边界核对

- **单据贯通**：`GET /mall/app/order/{orderId}` 详情里 `creditApplyNo` / `creditContractNo` / `billNo` 三号齐全、指向同一客户；credit 侧按 `credit_contract_id` 能查到借据与还款计划。
- **拒绝路径**：换一个会被风险拒绝的客户下单 → 订单 `status=CREDIT_REJECTED`，`cancelReason` 记录拒绝原因；客户取消后库存回补。
- **幂等**：对同一已授信订单重复调 `deliver` → 不重复放款、不重复占额（`applyLoan` 以商城订单号幂等）；重复投递授信/用信回写 → 订单状态不重复变更（mall 状态只前进 + Outbox 唯一约束）。
- **首付越界**：`downPayment >= 商品总价` 时下单被拒，提示「首付金额不能大于或等于商品总价」，不落库不扣库存。

## 五、验收通过标准

- 状态流转完整：`待授信 → 已授信 → 还款中`（或终止于 `已拒绝` / `已取消`）。
- 三号（授信申请号、授信合同号、借据编号）贯通可查。
- 授信前置成立：交付前绝无借据/放款；交付后才用信放款。

## 六、2026-12-19 离线功能与故障验证

- 前端执行 `pnpm --dir plus-ui lint` 与 `pnpm --dir plus-ui build:dev` 均通过；本地浏览器使用合成数据验证分期详情字段、权限移除和交付按钮防重，未连接远程后台。
- `MallCreditOfflineFaultIntegrationTest` 由 Surefire 实际执行 6 条，0 失败/错误/跳过，覆盖拒绝后重复取消、授信后交付前取消、响应丢失后查单恢复、并发交付、H2 条件更新及用信请求唯一约束。
- 当次报告：mall 103 条、credit 160 条，均 0 失败、0 错误、0 跳过；组合服务、真实 MyBatis Mapper 和 H2 验证库存只回补一次、额度/借据/还款计划不重复。
- 新增取消脚本：`ry-mall-credit-cancel.sql`、`postgres/ry-mall-credit-cancel.sql`、`ry-credit-installment-cancel.sql`、`postgres/postgres_ry_credit_installment_cancel.sql`。部署环境执行与真实 Dubbo/供应商验证仍属 `verify-migrated-business-environments`，本记录不代表生产验收通过。

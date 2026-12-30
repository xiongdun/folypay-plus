# Design

## Context

现有 `plus-ui/src/store/**` 与 `folypay-mall` 门店模块已具备员工双阶段登录、门店会话、订单/提车列表、一次性上传 ticket、版本化证据、交付落地与 FOAL 渠道适配，但“代客下单”（`StoreOrderService.createOrder` → `AppOrderServiceImpl.createForStore`）仍走旧同步授信进件，要求录入姓名/证件/首付/期数/VIN，并把 `mall_order.user_id` 写成员工 ID，导致客户 H5 无法看到和继续办理。需求与行为约束见 `proposal.md` 与 `specs/**`。

约束：
- `mall_order.user_id` 当前为 `NOT NULL`；`contact_name` 默认空串；`down_payment/installment_amount/installment_term` 有数值默认值；`vehicle_vin` 可空。
- 版本化授信草稿 `createCreditDraft` 要求 `CustomerBasicInfo` 的证件类型、证件号码、姓名非空；`PurchaseCreditJourneyService.requireOwnedOrder` 当前要求 `purchaseProcessId != null`。
- `LoginUser` 不含手机号；手机号仅保存在 system 的 `sys_user.phone_number`。
- 现有 FOAL 建单命令要求 `userName` 和 `contactPhone`；仓库目前仅有证件 OCR，无 VIN OCR 能力。
- 既有 `/store/purchase` 到店成交流程、旧直接订单、旧分期旅程继续保持兼容。

## Goals / Non-Goals

**Goals:**
- 把 `/store/orders/new` 升级为原型的三步代客下单并打通客户认领、版本化授信选方案、八节点只读进度和提车核销/手机上传闭环。
- 复用现有上传 ticket、证据版本、交付触发用信、FOAL 适配与门店审计框架，不复制第二套基础设施。
- 通过新流程开关灰度，旧流程与存量订单不受影响。

**Non-Goals:**
- 不实现原生 App，App/H5 共用商城 H5 会话与页面；二维码落地为配置的 App 下载或 H5 地址。
- 不替换业务后端的真实支付渠道、不做 FOAL 真实环境验收、不迁移存量订单数据。
- 不改变 `/store/purchase` 客户先建流程 + 到店码的既有语义和 `mall/purchase-process` 规格。

## Decisions

### D1 代客订单归属：可空客户 + 认领表
- `mall_order.user_id` 改为可空，新增 `source` 枚举值 `STORE_ASSISTED`（与 `STORE_PC`/`PURCHASE_FLOW`/`CUSTOMER` 区分），建单时不写客户、不写 VIN，`contact_name` 暂存空串，`down_payment/installment_amount/installment_term` 暂存 0，待客户选方案后由服务端回写。
- 新增 `mall_order_claim` 表（`order_id` 唯一、`store_id`、`phone_hash`、`claimed_user_id`、`claim_request_id`、状态与时间），记录认领事实与幂等。
- 手机号规范化：统一转为 E.164 数字串（区号 + 号码）后计算哈希用于匹配，界面展示保留原格式；认领以 `UPDATE mall_order ... WHERE order_id=? AND user_id IS NULL` 条件更新保证并发唯一。
- 匹配客户手机号需要 system 侧新增按 `userId` 查询手机号的 Dubbo 契约（如 `RemoteUserService.getUserPhoneNumber(Long)`），mall 只在校验认领时调用并做审计。备选“把手机号放进 LoginUser 令牌”会扩大敏感字段暴露面；备选“给 `mall_order.user_id` 填员工 ID”已在现状验证不可行。
- 未认领订单仅门店工作台可见；客户侧“我的分期”仅返回已认领给当前客户以及手机号匹配的待认领提示；明细接口继续按归属校验，非匹配一律按不存在处理。
- 同一规范化手机号（`contact_phone_hash`）至多允许一笔未完结在途代客订单：状态为已完成、已取消、已拒绝等终态之外的订单视为在途，建单前按手机号哈希加锁/唯一条件检查，存在在途订单时拒绝创建并提示先完成或取消；在途限制覆盖不同门店与不同员工。

### D1a 代客下单支付方式与范围
- 轻量代客下单支持“全款”与“分期”两种支付方式：分期走版本化授信旅程（客户认领后选方案）；全款创建后不走授信进件，记录收款来源归属（线下/线上，默认线下由门店收款）并由既有交付流程完成交付。
- 旧 `/store/purchase`（客户先建流程 + 到店码）、旧直接订单（`/store/orders/new` 旧表单开关关闭时）与门店自有收款流程继续并行保留，不迁移存量数据。

### D2 授信旅程复用：参数化 `PurchaseCreditJourneyService`
- 放宽 `requireOwnedOrder`：允许 `purchaseProcessId != null` 的流程订单，或 `source = STORE_ASSISTED` 且 `user_id = 当前客户` 的代客订单；其余归属、版本、服务端门禁逻辑保持不变。
- H5 路由：`credit.vue` 的流程号改为可选参数，新增 `/shop/purchase/credit/:orderNo` 路由复用同一组件；`installmentEntryTarget` 对无流程号代客订单直接指向该路由。旧旅程入口收到代客订单时重定向到新路由，不形成循环。`/shop/purchase/:processNo` 流程页只服务流程订单，代客订单的交付/借据/还款入口由该订单对应的授信/流程详情页承接。
- `state`/`draft` 对尚无授信草稿的代客订单返回可区分的“待填写”状态（如 `nextStep=FILL_DRAFT`），H5 渲染资料表单；现有 `state == null` 的等待态保持不变。

### D3 授信草稿创建时机与首付/期数后置
- 代客建单只落商城订单，不立即调用旧同步 `applyCredit`，也不建占位自然人。
- 客户认领后在 H5 首次保存有效个人资料（含证件类型/号码/姓名/CURP）时：以 `orderNo` 作为 `createCreditDraft` 的稳定请求号同步调用信贷建草稿，成功后回写 `credit_apply_no`；失败/超时按原请求号查询恢复，不创建第二份申请。`PurchaseCreditJourneyService.saveDraft` 对 `creditApplyNo` 为空且来源为 `STORE_ASSISTED` 的订单走“首存创建草稿再保存”分支。
- 草稿首次保存仍需要一个暂行首付/期数用于产品匹配与风控初评：采用商品配置的最低首付与默认期数（暂存于申请与订单，待客户选方案后覆盖），在 `credit_apply` 上保留该暂行值并在选方案后更新，不把暂行值当作已确认方案。
- 客户选方案：新增 `RemoteCreditService.selectOffer` 与 mall 接口 `POST /app/purchase-credit/{orderNo}/offer/select`，入参 `{requestId, downPayment, term}`。信贷侧校验：
  - 申请已风控最终通过且存在可选择的核准结果；未确认/未签署；
  - `downPayment` 满足产品与核准给出的最低首付约束，且 `0 < downPayment < goodsPrice`；
  - `applyAmount = goodsPrice - downPayment` 与 `term` 满足核准额度/期限范围和产品 `minAmount/maxAmount/minTerm/maxTerm`；
  - 按现有方案计算逻辑生成新 `credit_approved_offer`（新 `offerVersion`，旧未确认方案置 `REPLACED`，合同预览同步刷新），返回完整费用与还款预览；
  - 成功后 mall 回写 `mall_order.down_payment/installment_amount/installment_term`；客户确认/签署后拒绝再次选择。
- 约束来源：现有 `CreditApprovedOffer` 已有 `approvedAmount/term/interestRate/riskSuggestAmount/riskSuggestTerm/downPaymentAmount/downPaymentRate` 与产品上下限，选方案校验组合使用；“最低首付”在车型/商品配置（新字段或产品配置）中维护，由目录与信贷校验共同读取。备选“只保留单方案、客户仅能确认”改动小但不满足原型，作为灰度期降级开关而非最终方案。

### D4 VIN 后置与交付校验
- 代客订单建单不写 `vehicle_vin`；提车核销弹层提交 `VIN` + 证据版本 + 两项确认。`StoreEvidenceService.precheck/assertDeliverable` 去掉“VIN 必须等于订单已有 VIN”与紧急联系人/授权门禁；VIN 只在提交核销或证据中有值时校验 17 位格式（不含 I/O/Q）。
- 确认提车时在同一事务内：校验两项勾选与状态门禁 → 若启用 FOAL 用本次 VIN 调用 `FoalChannelService.validateVehicle`（校验 VIN、车型、订单归属；`FoalStoreChannelAdapter` 不再与订单空 VIN 比较，改用传入 VIN）→ 通过后回写 `mall_order.vehicle_vin`、锁定证据、进入既有 `StoreDeliveryService.confirm` 的 FOAL 交车 + 用信 / 放款链路。
- FOAL 交车失败错误映射为可区分的业务错误码（如 `FOAL_VIN_MISMATCH`），前端在弹层展示红字并保留输入，允许修改 VIN 后以新请求/重试重提；内部门店渠道接受合法 17 位 VIN 并首次写入。
- 已知取舍：`StoreDeliveryService.dispatch` 的渠道通知载荷读取最终 `vehicle_vin`，需保证在回写后再入队；`InternalStoreChannelAdapter.validateVehicle` 改为“订单已有 VIN 时须一致，无 VIN 时接受首次合法 VIN”。

### D5 证据与上传三步流
- `StoreWorkbenchProperties.requiredImages` 保持 `STAMP, FRONT, REAR, LEFT, RIGHT`，`vinImageRequired` 默认改为 `false`；`StoreEvidenceService` 允许 `vin` 暂缺或与草稿阶段分离，在提车确认时最终固定。
- `store_evidence` 增列 `emergency_contact_relationship`；`EvidenceRequest/EvidenceResponse` 增加对应字段；紧急联系人保存走独立端点或随证据版本保存，precheck 不再把它作为缺失项；授权标记不再门禁。
- 手机上传页按 VIN（可跳过）→ 钢印 → 四向前后左右三步展示；`StoreEvidenceService` 保存接口继续按版本追加；“确认上传”由前端在前端四向齐全时开放，服务端仍校验必需证据。为支持“跳过后手输 VIN”，上传会话允许不带 VIN 完成上传，并在 PC 弹层输入框留空可编辑。
- VIN OCR：首期不接入 OCR 供应商，VIN 输入框保持可编辑，店员按钢印手工录入或修改；保留上传图片与 VIN 字段结构，后续接入 OCR 时只需回填该字段。
- 照片仍存 resource 加密对象并由受控 URL 回显；若 FOAL 实际要求可访问 URL，则由渠道适配层换取短时受控地址，不改证据归属。门店侧不保存明文原图。

### D6 八节点时间线与概览
- `StoreOrderService.timeline` 增加代客订单分支：从 `RemoteCreditGrantStateVo`（`latestVersionStatus/riskProcessStatus/riskFinal/accepted/signed/contractEffective/nextStep` 等）与本地交付/核销事实推导八节点；缺少“资料提交/人脸完成/风控通过”时间点时扩展信贷只读投影字段（不新增写接口）。状态只读，任何重复/迟到事件不回退节点。
- 概览 `overview()` 返回今日代客下单、待客户办理、待到店提车、本月已交付与进行中订单列表；时间边界使用新增配置 `mall.store.business-zone-id`（默认 `America/Mexico_City`）。列表按 `update_time`（无则 `create_time`）倒序。
- 订单摘要增加车价、方案（首付/期数/每期）、更新时间、车型多语言名称与门店展示状态；原型要求对授权门店员工展示完整手机号/姓名，替换当前 `maskName/maskPhone/maskVin` 对代客订单的输出并写入查看审计。`CURP 后四位` 由信贷新增只读远程摘要提供（只返回后四位），不在门店库冗余完整 CURP。

### D7 FOAL 车型目录与建单时机
- 为已同步的 FOAL `PRODUCT` 映射新增门店目录投影查询（解析已存 payload 或投影表）：返回车型、配置、配色、含税价、最低首付与快照时点；不返回库存。FOAL 关闭时回退本地 `mall_goods` 在售商品投影，以保证内部门店流程可用。价格以映射/本地商品当前含税价为准，不复制到订单之外。
- FOAL 启用且建单时没有姓名：FOAL 建单姓名必填，采用“手机号占位 + 延迟到客户认领后再建 FOAL 单”——门店建单不调用 FOAL，认领后以原门店稳定请求号向 FOAL 建单，未取得客户姓名时用手机号作为 `userName` 占位值，不伪造真实姓名；结果未知沿用 `FoalChannelService` 原请求号查单恢复，不重复建单。
- 车型目录、订单、交付映射与对账沿用现有 `FoalExternalMapping`/`FoalChannelRequest` 与新流程开关。

### D8 门店登录/选店与前端结构
- 登录保持账号+密码；多店时前端在登录页弹出 `el-dialog` 选择门店（选项增加地址字段，由 `RemoteStoreEmployeeAuthVo.StoreOption` 下发，来自 `mall_store` 地址），按员工 id 在 `localStorage` 记忆上次门店；单店直进。登录失败统一映射为“账号或密码不正确”。`StoreHeader` 移除“切换门店”入口，保留退出；已认证用户直接访问 `/store/select` 仍走安全重选逻辑。
- 门店端页面拆分：`overview.vue`（4 指标 + 订单表）、`order-create.vue`（三步向导与草稿态，含全款/分期选择）、新增 `order-created.vue`（待客户办理：订单摘要、二维码/复制链接、查看进度）、`order-detail.vue`（8 节点、方案金额、确认提车、复制办理链接）、新增 `pickup` 弹层组件与 `order-done.vue`（归档摘要、打印）、`upload.vue`（三步上传）、`UploadTicketPanel.vue`（缩略图与可编辑 VIN 输入框）。状态、命令、标签、i18n 三语同步更新。
- 客户 H5：`installment/views/list.vue` 与路由增加待认领提示与代客订单入口；复用 `purchase/views/credit.vue` 增加无草稿“待填写”与选首付/期数步骤；办理链接跳转 `/shop/purchase/credit/:orderNo`（登录后安全回跳）。

### D9 审计、权限与隐私
- 复用 `StoreAccessService` 权限（`store:*` 即满足），不引入职位差异；新增审计动作：`CLAIM`、`ORDER_VIEW_SENSITIVE`、`VIN_RECOGNIZE`、`VIN_VALIDATE_FAIL`、`PICKUP_CONFIRM`、`EMERGENCY_CONTACT_SAVE`。敏感字段继续按最小化展示，新增审计与日志脱敏检查。

### D10 迁移与开关
- 新流程由 `mall.store.assisted-order.enabled`（环境变量 `MALL_STORE_ASSISTED_ORDER_ENABLED`，默认关闭或按现有开关惯例配置）控制；开启时 `/store/orders/new` 走新向导与新接口，关闭时保留旧表单行为，旧订单可继续查询。
- 数据库变更同步四套全量脚本并补充 `script/sql/legacy/ry-mall-store-assisted-order.sql` 及 PostgreSQL 回滚脚本；`mall_order` 加可空 `user_id`、`claim_status`、`contact_phone_hash` 等列，新增 `mall_order_claim`，`store_evidence` 加关系列；库存仍按现有本地规则在代客订单创建时扣减，如需 FOAL 渠道不扣库存通过配置区分。
- 待 `migrate-store-workbench-foal` 与本变更同时归档前，合并两份 `mall/store-workbench`、`mall/foal-channel` 增量，避免能力重复或冲突。

## Risks / Trade-offs

- [手机号错录/被他人认领] → 两次输入 + 规范化哈希 + 登录手机号匹配 + 条件更新 + 限流与审计；未匹配按不存在处理，不泄露订单。
- [FOAL 建单/交车跨系统结果未知] → 沿用原请求号查单与 Outbox 恢复，不重发；VIN 校验失败按业务拒绝不推进交付。
- [选方案后金额与首付/合同不一致] → 服务端单一事实源回写订单与信贷申请，确认/签署后再改一律拒绝；首付入口继续校验方案版本与金额币种。
- [授信草稿首次保存同步调用失败] → 按原请求号查询恢复并返回可重试状态，不生成第二份申请或假自然人档案。
- [VIN OCR 供应商缺失] → 端口化识别能力，默认关闭时保留可编辑手工输入，不阻断提车。
- [敏感信息展示扩大] → 仅限当前门店授权会话，按操作审计并继续限制跨门店与客户取货码返回。
- [两份未归档 store-workbench 规格冲突] → 归档前合并基线增量并同步主 spec。

## Migration Plan

1. 执行数据库增量（客户归属可空、来源、认领表、证据关系列、索引）并在测试环境验证回滚脚本。
2. 配置 `MALL_MYBATIS_ENCRYPT_PASSWORD`、业务时区、FOAL 开关与新流程开关；先以内部渠道（FOAL 关闭）启用新代客下单流程。
3. 部署后端（mall/credit/auth/resource 契约与接口）与前端，灰度门店开启开关；旧 `/store/purchase`、旧直接订单保持可用。
4. 验证通过后启用 FOAL 沙箱/生产映射与车型目录，按门店放量；出现异常回滚时关闭新流程开关，已创建订单继续查询/恢复，不删除认领与证据记录。

## Open Questions

- VIN OCR 具体供应商与计费接入方式可在实现时通过端口配置确定，不影响接口与流程。
- FOAL 真实环境是否接受受控附件短时 URL 与占位/延迟建单策略需在外部环境验收时确认并记录到集成矩阵。

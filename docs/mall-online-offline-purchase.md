# 线上线下成交流程实现说明

## 事实归属

- `mall_purchase_process` 是销售流程主表，只保存客户、入口、目标门店、阶段和关联，不保存收款、授信或放款状态。
- `mall_purchase_process_event` 是只增时间线，不是资金或交付真相。
- `mall_order.purchase_process_id` 关联流程；订单客户始终为流程客户，`employee_id` 只表示经办员工。旧订单该字段为空，继续旧流程。
- `mall_visit_pass` 只保存一次性到店码摘要；`mall_store_visit` 保存员工核验形成的到店事实。
- `mall_collection_order` 是商城全款收款尝试，独立于信贷支付；`success_lock` 唯一键保证一个订单最多一个成功收款。`mall_collection_refund` 是只增退款冲正事实。
- `mall_fulfillment_profile` 按 GOODS、CATEGORY、DEFAULT 优先级选择履约要求；内置 `STANDARD_BUILTIN` v1 用于普通商品。手机交付不要求 VIN。
- `mall_order_delivery` 保存交付登记、所用配置快照、设备标识与客户确认。
- `mall_purchase_outbox` 是商城可靠命令，不是业务结果表；`mall_purchase_order_request` 是流程下单幂等映射。

信贷侧（不在商城库，不跨库直连）：

- `credit_apply` 新流程写 `mall_user_id` 与 `versioned_business_key=商城订单号`；旧申请这两列为空，旧语义保留。
- `credit_apply_version` 保存每个可编辑草稿/正式冻结版本、独立 `request_id`、内容哈希和风险请求号。状态为 `DRAFT/FROZEN/OFFERED/CONFIRMED/SIGNED/REJECTED/BLOCKED/SUPERSEDED`，只有有效 `FROZEN` 版本能形成当前方案。
- `credit_approved_offer` 保存版本化核准方案、有效期、费用与预览、客户接受和签署状态。风控通过只生成 `ACTIVE` 方案；客户接受后为 `CONFIRMED`，签署并生效后为 `SIGNED`，过期/替换/取消分别为 `EXPIRED/REPLACED/CANCELLED`。合同在签署前是 `SIGNING/PENDING`，签署后在同一信贷事务变为 `SIGNED/EFFECTIVE` 并开立 `NORMAL` 额度。
- 客户确认和签署命令写入 `credit_installment_command`，新命令类型是 `OFFER_CONFIRM_V2/OFFER_SIGN_V2`，以请求号和内容哈希幂等；新 API 只接受本人 `actorType=CUSTOMER`。
- 版本化申请的首付、支付查询按商城账户 ID 定位，内部合同和支付单仍使用 credit 客户ID；取消沿用原远程接口但会作废方案、终止未占用合同并关闭额度。完整迁移见信贷版本化增量脚本，本说明不复制实现细节。

迁移：`script/sql/legacy/ry-mall-online-offline-purchase.sql`、`script/sql/legacy/postgres/ry-mall-online-offline-purchase.sql` 及对应回滚脚本。仅应用于商城库；不重写历史订单。

## 开关

`mall.purchase.enabled` 默认关闭。关闭后新入口拒绝，旧订单和已发生业务仍可查询、恢复和处置。`visit-pass-ttl` 控制到店码有效期，第一版仅 `STAFF_CODE` 核验方式。

## 主要接口

商城客户 H5（`/mall` 前缀）：

- `POST /app/purchase-process`：点击预约到店或到店购买后建单/恢复；`requestId` 幂等。
- `GET /app/purchase-process/{processNo}`、`GET /app/purchase-process/{processNo}/orders`：本人流程和订单尝试。
- `POST /app/purchase-process/{processNo}/orders/{orderNo}/cancel`、`POST /app/purchase-process/{processNo}/close`：取消未成交尝试；已收资金、退款或授信未清时拒绝，只有义务清完才可关闭。
- `GET /app/purchase-process/{processNo}/progress`：根据真实事实返回 `nextAction` 和 `allowedActions`；它只是导航结果，任何命令继续在服务端重新校验。
- `PUT /app/purchase-process/{processNo}/target`：到店前改目标，旧凭证失效。
- `POST /app/purchase-process/{processNo}/visit-pass`：生成或替换一次性到店码，明文只在响应返回。
- 客户在 H5 从流程自助下单尚未开放；第一版由员工工作台发起。
- `/app/purchase-collections/orders/{orderNo}/...`：确认或拒绝线下收款、查询退款并确认退款。
- `/app/purchase-online-collections/orders/{orderNo}/...`：创建或查单恢复线上全款。
- `/app/purchase-deliveries/orders/{orderNo}` 与 `.../{deliveryId}/decision`：查看交付材料并确认收到商品。
- `/app/purchase-credit/{orderNo}/...`：查询版本化授信状态、保存草稿、正式提交、确认核准方案、签署合同；执行人来自登录会话，不接受客户端代办身份。

门店工作台（`/mall/store/workbench`）：

- `POST /purchase-processes/{processNo}/visit-passes/verify`：核验到店，权限 `store:visit:verify`。
- `POST /purchase-processes/{processNo}/orders`：接待员工创建全款或分期订单。
- `POST /purchase-collections/orders/{orderNo}/offline`：登记线下实收。
- `POST /purchase-collections/orders/{orderNo}/collections/{collectionId}/refunds`：登记线下退款。
- `POST /purchase-processes/{processNo}/orders/{orderNo}/deliveries`：登记交付材料，等待客户 H5 确认。

旧后台 `/order/complete`、`/order/deliver` 和旧门店工作台交付对流程订单均拒绝，避免绕过客户确认和资金门禁。

## 手机正常路径

1. 已登录客户在商品页选择目标门店，点击“预约到店”或“到店购买”，得到流程编号并生成到店码。
2. 门店员工进入“到店成交”，输入流程号与客户出示的到店码，核验成功后发起全款或分期订单；此步不调用 credit。
3. 全款：员工登记实收，客户 H5 对本人订单确认，成功后员工登记设备 IMEI/序列号与订单取货码，客户 H5 确认收到商品，流程成交。
   线上：客户发起线上支付，渠道最终成功回调/查单入账；浏览器返回不直接算成功。
4. 分期：商城 Outbox 创建版本化授信草稿；客户完成资料、身份验证、授权后正式提交，风控最终通过生成核准方案；客户确认方案并签署，合同生效且额度激活后才可首付。员工交付登记、客户确认后 Outbox 以稳定请求号发起用信；放款最终成功后流程才成交。
5. 分期首付成功后取消未交付订单，流程不得在退款完成前关闭。已交付但用信最终拒绝进入“异常待处理”，不自动回补库存。

## 取消、再次下单与关闭

- 流程订单不能调用旧 H5/后台取消入口，必须取消具体未成交尝试。未交付且无已成功资金时可取消并幂等回补库存。
- 全款已成功时必须先完成全额退款；分期首付已成功时当前版本明确拒绝普通取消，不能绕过退款或关闭授信。
- 分期尝试取消后先进入等待授信关闭状态，授信取消请求成功后才恢复为已到店，员工可再次发起新订单；旧订单保持取消，不退回到处理中。
- 有未取消订单、授信关闭未成功或退款未完成的流程不能关闭；异常待处理仍是活跃流程。
- 客户 H5 可查询流程、订单、收款、退款、交付与统一进度；员工端办理到店核验、下单、线下实收与交付登记。

## 尚未完成的交付项

- 线上全款已定义独立 `MallCollectionGateway` 边界、交易/查单/退款入账服务，但尚未绑定具体收银供应商与生产验签回调入口；未配置适配器时接口明确失败，不会伪造成功。
- 本地验收可设置 `MALL_PURCHASE_MOCK_ONLINE_ENABLED=true` 使用 `MALL_MOCK` 渠道；只接受 `CARD`，创建后为待支付，`POST /app/purchase-online-collections/orders/{orderNo}/{collectionId}/mock-success` 仅对 Mock 交易模拟最终成功。它沿用真实入账和唯一键，但不是生产回调验签，不能用于生产或冒充供应商验收。
- H5 新页面已完成预约/到店码、全款确认、交付确认和方案确认；完整客户授信资料、身份验证、合同签署和首付的页面编排仍复用/接入现有分期组件，当前后端入口已就绪，不能把当前页面当作全部分期 UI 已完成。
- 生产级监控告警、预发布真实拓扑、人工客服与门店操作演练、Oracle/规范全量脚本同步仍待完成；不能以 H2 通过宣称生产验收完成。

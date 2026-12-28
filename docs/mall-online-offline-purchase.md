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
- `credit_approved_offer` 保存版本化核准方案、确认截止、签署截止、费用与预览、客户接受和签署状态。风控通过只生成 `ACTIVE` 方案；客户在原确认截止前接受后为 `CONFIRMED` 并获得独立 `sign_valid_until`，签署并生效后为 `SIGNED`。有效状态按绝对时刻投影为 `EXPIRED`，替换/取消为 `REPLACED/CANCELLED`。合同在签署前是 `SIGNING/PENDING`，签署后在同一信贷事务变为 `SIGNED/EFFECTIVE` 并开立 `NORMAL` 额度。
- 客户确认、重新获取和签署命令写入 `credit_installment_command`，新命令类型是 `OFFER_CONFIRM_V2/OFFER_RENEW_V1/OFFER_SIGN_V2`，以请求号和内容哈希幂等；新 API 只接受本人 `actorType=CUSTOMER`。
- 版本化申请的首付、支付查询按商城账户 ID 定位，内部合同和支付单仍使用 credit 客户ID；取消沿用原远程接口但会作废方案、终止未占用合同并关闭额度。完整迁移见信贷版本化增量脚本，本说明不复制实现细节。

迁移：`script/sql/legacy/ry-mall-online-offline-purchase.sql`、`script/sql/legacy/postgres/ry-mall-online-offline-purchase.sql` 及对应回滚脚本。仅应用于商城库；不重写历史订单。

## 开关

`mall.purchase.enabled` 默认关闭。关闭后新入口拒绝，旧订单和已发生业务仍可查询、恢复和处置。`visit-pass-ttl` 控制到店码有效期，第一版仅 `STAFF_CODE` 核验方式。

商品详情页的“立即购买”“到店购买”统一进入销售流程：已登录且已选目标门店时调用 `POST /app/purchase-process`（入口 `BUY_IN_STORE`）并进入流程详情；未登录先登录回跳，未选门店先引导选择门店回跳；流程关闭或创建失败时提示且不创建旧直接订单。旧 `/shop/checkout/{goodsId}` 路由重定向到对应商品详情，保留 `checkout.vue`、`POST /app/order` 与后台 `/mall/order/complete/{orderId}` 仅用于历史直接订单的查询、取消和后台完成兼容，新商城入口不再调用旧直接下单。

## 主要接口

商城客户 H5（`/mall` 前缀）：

- `POST /app/purchase-process`：点击预约到店、到店购买或立即购买后建单/恢复；`requestId` 幂等。立即购买复用 `BUY_IN_STORE` 入口，不再调用旧直接下单接口 `POST /app/order`。
- `GET /app/purchase-process/{processNo}`、`GET /app/purchase-process/{processNo}/orders`：本人流程和订单尝试；订单响应中的取货码 `pickupCode` 只返回给流程归属客户，非归属客户按流程不存在处理。员工创建订单和工作台订单摘要/详情/时间线不返回取货码。
- `POST /app/purchase-process/{processNo}/orders/{orderNo}/cancel`、`POST /app/purchase-process/{processNo}/close`：取消未成交尝试；已收资金、退款或授信未清时拒绝，只有义务清完才可关闭。
- `GET /app/purchase-process/{processNo}/progress`：根据真实事实返回 `nextAction` 和 `allowedActions`；它只是导航结果，任何命令继续在服务端重新校验。
- `POST /store/workbench/purchase-processes/{processNo}/take-over/{requestId}`：同授权门店的另一名员工接手流程，只更新当前经办员工并追加交接事件，不改变客户、到店事实、订单或资金。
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

旧后台 `/order/complete`、`/order/deliver` 和旧门店工作台交付对流程订单均拒绝，避免绕过客户确认和资金门禁。存量无流程直接订单仍保留原订单号、状态与查询/取消接口，后台可通过 `/mall/order/complete/{orderId}` 按旧语义完成待付款直接订单。

## 手机正常路径

1. 已登录客户在商品页选择目标门店，点击“预约到店”“到店购买”或“立即购买”（后两者复用 `BUY_IN_STORE` 销售流程入口），得到流程编号并生成到店码；不再创建无流程直接订单。
2. 门店员工进入“到店成交”，输入流程号与客户出示的到店码，核验成功后发起全款或分期订单；此步不调用 credit。流程订单创建后，客户在本人流程详情页订单卡片看到服务端返回的取货码和基于订单/收款/交付事实的下一步提示（待确认收款、已收款待交付、待确认收货、已完成等）。
3. 全款：员工登记实收，客户 H5 对本人订单确认，成功后员工登记设备 IMEI/序列号并手工输入客户出示的订单取货码，客户 H5 确认收到商品，流程成交。员工端工作台订单列表、详情和时间线均不返回取货码，必须由客户本人在流程页出示。
   线上：客户发起线上支付，渠道最终成功回调/查单入账；浏览器返回不直接算成功。
4. 分期：商城 Outbox 创建版本化授信草稿；客户完成资料、身份验证、授权后正式提交，风控最终通过生成核准方案；客户确认方案并签署，合同生效且额度激活后才可首付。员工交付登记、客户确认后 Outbox 以稳定请求号发起用信；放款最终成功后流程才成交。
5. 分期首付成功后取消未交付订单，流程不得在退款完成前关闭。已交付但用信最终拒绝进入“异常待处理”，不自动回补库存。

## 客户入口与门店恢复操作

- 未登录打开商品页“预约到店/到店购买/立即购买”先进入商城登录；登录后回跳同一目标，普通浏览不调用建单。流程页 `/shop/purchase/{processNo}` 需要商城登录，只能读取本人流程。旧 `/shop/checkout/{goodsId}` 书签会重定向到商品详情，不再生成无流程直接订单。重复点击或网络重试使用同一建单请求号；并发重复请求由数据库唯一约束只保留一张流程单。
- 到店前在流程页修改目标门店或意向商品后，旧门店码立即失效；重新生成的到店码明文只在当前响应展示，数据库只存摘要，旧码仍不可用。有效期由 `mall.purchase.visit-pass-ttl` 控制，跨店、过期或重复消费均拒绝。
- 员工工作台按流程号加客户到店码核验；成功后在响应中读取到店记录与流程。刷新页面后客户从原流程号恢复，已生成且未过期的码可重新生成，流程记录和事件不重复。已到店后不能改目标；员工可同门店接手，客户归属不变。
- 本地 H2 走查与路由测试覆盖：登录保护、预约/到店入口建单恢复、并发建单唯一、改店使旧码失效、重新生码、跨店/过期/重复核验失败、成功核验和恢复查询。前端 3 种语言沿用商城 i18n，新到店凭证不写入日志或分析事件。
- 浏览器端到端使用真实 Chrome：在 375×812 与 1440×900 下检查无横向溢出；H5 验证未登录跳转到带原路径的登录页、登录提交后返回原流程、到店凭证仅在页面展示且不进入控制台日志、键盘 Enter 确认收款、刷新后以服务端结果为准，并可进入“我的分期与还款”。Axe WCAG 2 A/AA 检查没有 serious/critical 违规，主按钮和提示文字对比度达到要求。
- 第二阶段的客户扫码自助核验和客户 H5 自主发起订单尚未启用；到店事实已带 `arrivalMethod` 属性，后续入口必须复用同一到店事实和订单命令，不另建第二套收款或授信。

## 门店员工后台维护

- 后台菜单“商城管理 → 门店员工”（路径 `/mall/store-employee`）支持按账号、姓名、状态、授权门店查询，新增/编辑员工，分配可登录门店和门店权限，新增或重置密码，停用员工并撤销全部授权。停用不删除员工历史记录，已有订单的经办人归属保持不变。
- 接口为 `/mall/store-employee/list|/{employeeId}|POST|PUT|DELETE`，需要 `mall:store:employee:list/query/add/edit/remove` 权限。界面路径 `mall/store-employee/index`，菜单与按钮权限可在 `script/sql/legacy/ry-mall-store-employee-admin.sql` 增量添加。
- 只有启用员工、启用员工门店授权、启用门店三者同时满足才能登录；密码由后端 BCrypt 摘要保存，列表/详情不返回摘要，操作日志不记录密码字段。

## 客户帮助、门店作业与客服异常手册

- **客户到店码**：只在个人流程页展示，限目标门店、有效期且一次性使用；不可截图转交他人。改目标后旧码失效，刷新后重新生码即可，旧码不能恢复。到店后目标门店和商品不能再改，需由授权门店员工接手。
- **客户确认**：线下实收必须客户本人在 H5 确认；员工登记不算成功。客户拒绝后原收款尝试失败，可重新选择线上。交付需客户本人确认，客户不能自行把未确认交付改为完成；分期方案确认与签署也必须本人操作，员工不能代签。流程订单页的下一步提示只根据服务端返回的订单状态、收款与交付事实计算，客户确认前不显示已收款或已完成。
- **流程订单取货码**：仅归属客户本人在流程详情页可见并用于到店交付时向员工出示；其他客户无法读取该流程或取货码，门店工作台订单列表、详情、进度时间线和员工创建订单响应均不包含取货码，员工须核验客户当场出示的取货码并手工录入，不能从员工端查询或代客户展示。
- **不能自行更改的动作**：已成功收款不能退回待支付，已生效合同和额度不能直接改回草稿，已成交/已放款流程不能关闭或重开，已确认交付不能取消库存。退款只能登记后按原收款/原退款单处理，不能重复发起。
- **异常结局**：支付未知显示“查询原交易”，不显示成功也不引导重复付款；重复全款成功显示异常待处理；交付后放款拒绝显示异常待处理且不回补库存。客服只能查询原请求号、指导恢复或登记异常处置，不能直接改状态、删除收款或重复登记退款。
- **门店作业**：先核验到店，再按流程客户发起订单；线下收款登记需凭证摘要，交付需订单取货码、领取人、商品标识和客户确认；线上退款只能对原成功收款登记。出现异常时保留原请求号交给客服，不重新建流程。
- **工作台订单识别与详情**：工作台订单列表与详情返回流程号 `processNo`、付款方式 `payType`、下单商品多语言快照名称与数量，不返回客户取货码；旧直接订单 `processNo` 为空并显示为旧订单。流程订单详情展示商品快照名称、付款方式、流程号和按服务端真实事实重建的进度，只显示已核验到店、已建单、收款待客户确认、已收款待交付、交付待客户确认、交付已确认、已完成或异常/取消等已到达节点，不再显示“未知进度”或未到达的放款/还款节点；旧直接现金订单显示待付款和“请到后台商城订单管理完成”的降级提示，不显示新流程操作、车辆证据或旧交付面板；旧分期订单保留原车辆证据、上传凭证与旧交付面板。流程订单详情隐藏旧上传、证据和旧交付面板，提供“继续办理”跳转到 `/store/purchase?processNo={processNo}`。
- **到店成交跨会话恢复**：到店成交页优先读取地址查询参数 `processNo` 并调用服务端流程状态恢复已核验状态和当前有效订单号，本地没有恢复缓存或更换浏览器会话也能继续办理；核验或创建订单后同步更新地址参数便于刷新和分享。切换流程号时清空上一流程的核验状态、订单号和本地请求号，只按新流程服务端状态展示，并继续由服务端校验门店归属、资金与客户确认门禁。
- **走查记录**：按本地 H2 走查手机全款和手机分期，员工建单客户归属正确，重复提交不重复扣库存，刷新后可恢复；收款/交付/用信状态与文档一致。分期异常后的补款与退货退款仅登记事实基础，当前没有完整人工工单，客服遇到放款最终拒绝需升级人工处理，不可在系统自行退款或关闭流程。

## 取消、再次下单与关闭

- 流程订单不能调用旧 H5/后台取消入口，必须取消具体未成交尝试。未交付且无已成功资金时可取消并幂等回补库存。
- 全款已成功时必须先完成全额退款；分期首付已成功时当前版本明确拒绝普通取消，不能绕过退款或关闭授信。
- 分期尝试取消后先进入等待授信关闭状态，授信取消请求成功后才恢复为已到店，员工可再次发起新订单；旧订单保持取消，不退回到处理中。
- 有未取消订单、授信关闭未成功或退款未完成的流程不能关闭；异常待处理仍是活跃流程。
- 客户 H5 可查询流程、订单、收款、退款、交付与统一进度；员工端办理到店核验、下单、线下实收与交付登记。

## 新流程 H5 授信

- 客户从流程页进入 `/shop/purchase/{processNo}/credit/{orderNo}`，先由 New Purchase Outbox 建好版本化草稿，再填写资料、上传证件正反面并同意授权，保存草稿。
- 身份验证通过统一的新流程入口完成 OCR、活体跳转和人证核验；请求号保存在本地以便按原请求号查询恢复，活体成功返回的受控 `captureResourceRef/captureSha256` 自动作为人证核验证据，不接受客户手填。
- 身份通过后正式提交草稿生成冻结版本，等待最终风控；随后只在新流程页确认当前方案版本并上传签署证据完成签署。首付由已适配新流程的支付入口发起，未知状态按原支付单查询恢复。
- 每一步仍由后端重新校验客户归属、版本、时效、KYC、授权、合同和金额；旧分期页面与旧旅程入口不改为新语义。

## 信贷进件、审批、合同与额度操作说明

- 商城订单创建后只投递建草稿命令；客户设置 `mall.purchase.enabled` 并正常登录后，从自身流程订单进入新 H5 授信页。资料保存只生成 `DRAFT`，不触发最终风控；同一 `requestId` 重试返回原结果，不同内容拒绝。
- 客户完成身份和授权后正式提交：`POST /app/purchase-credit/{orderNo}/submit`，body 为 `{requestId, application}`。`application` 复用分期资料结构；服务端覆盖订单、产品、金额、客户和币种。成功后版本为 `FROZEN`，仅对该冻结版本执行最终风控；旧版本回写只留审计，不能替换当前决定。
- 风控通过只生成当前 `ACTIVE` 核准方案（带 version/额度/期数/利率/费用/有效时间/预览），不是合同和可用额度。客户本人 `POST /app/purchase-credit/{orderNo}/offer/confirm`，body `{requestId, offerId, offerVersion}`；员工代办或旧/过期方案确认被拒绝。
- 方案确认、签署期限和业务时区由 `credit.offer.confirmation-valid-minutes/signing-valid-minutes/zone-id` 配置。状态返回带偏移量的 `expireAt/confirmBefore/signBefore/serverTime` 及服务端动作 `canConfirm/canRenew`；H5 只用服务端动作决定门禁。确认成功后从确认时刻起计算独立签署期限，确认截止到达不会让刚确认的方案立即过期。
- 尚未签署、付款或形成借据且满足当前版本/风险/产品条件的过期方案，客户本人可调用 `POST /app/purchase-credit/{orderNo}/offer/renew`，body `{requestId, offerId, offerVersion}`。服务端保留旧版本为 `REPLACED`，复制已核准条款生成递增 `offerVersion` 的新 `ACTIVE` 方案并等待客户重新确认；不重新下单、不重新付款。相同请求重试返回首次回执。
- 确认后为 `CONFIRMED`，合同仍是待签文本。客户本人 `POST /app/purchase-credit/{orderNo}/offer/sign`，body `{requestId, offerId, offerVersion, contractId, contractVersion, evidenceResourceRef, evidenceSha256}`；原契约对金额/版本幂等，签署证据使用受控资源引用。签名字段只是传输变量，不记录客户浏览器日志。
- 签署成功后同一信贷事务把合同置为生效并激活额度；任一失败整笔回滚。只有额度激活后首付入口才接受当前已被接受的方案、有效合同、准确首付金额币种和正确商城客户/订单。首付最终成功沿用原支付幂等，内部支付客户 ID 由服务解析。
- 运维查询 `GET /app/purchase-credit/{orderNo}/state` 得到 `applyNo/customerUserId/creditCustomerId/latestVersion/latestVersionStatus/activeVersion/riskStatus/riskFinal/offerId/offerVersion/offerStatus/serverTime/canConfirm/canRenew/accepted/signed/contractId/contractVersion/contractStatus/contractEffective/lineId/lineStatus/lineAvailableAmount/nextStep`。时间与编号核对使用 `credit_apply_version`、`credit_approved_offer`、`credit_contract`、`credit_line` 与 `biz_status_log`；`latestVersion` 是申请版本号，`offerVersion` 是方案版本，`contractVersion` 是合同版本，不能混用。
- 方案时效迁移：`script/sql/legacy/ry-credit-offer-continuity.sql` 或 PostgreSQL 对应脚本只增加可空的 `valid_until_zone/sign_valid_until`。历史方案没有时区时沿用部署系统时区，不回填或平移旧截止时间。
- 本地集成测试从草稿、身份/授权前置、正式冻结、旧版本晚到隔离、方案接受、签署事务回滚/激活到首付入口完整覆盖；测试环境 H2 用内部信用客户 ID 验证旧接口兼容，旧分期前端 108 项测试保持通过。当前未提供独立运营后台页面，运营方可通过状态接口和上述数据库事实核对，不能把 Mock/本地测试结果称为生产审批验收。

## 全款退款与线下转线上

- 线下收款保留员工登记、客户本人确认或拒绝；客户拒绝后旧尝试为 `FAILED` 终态，可再创建新的线上 Mock 尝试，旧尝试不能重新确认。
- 员工可对原成功的线上全款发起 `POST /store/workbench/purchase-collections/orders/{orderNo}/online-refunds/{collectionId}`；客户可在 H5 退款列表按原退款单调用 `POST /app/purchase-online-collections/orders/{orderNo}/refunds/{refundId}/recover` 查询恢复。
- 线上退款只有渠道返回最终 `SUCCESS`、金额币种一致且带渠道退款流水才写成功；未知、失败或重复回调不会改写成功结果，也不会产生第二笔成功退款。原成功收款保持 `SUCCESS`，退款独立作为冲正事实。

## 尚未完成的交付项

- 线上全款已定义独立 `MallCollectionGateway` 边界、交易/查单/退款入账服务；生产供应商验签回调仍需真实适配器，当前用显式启用的 Mock 渠道做本地验收。未配置适配器时接口明确失败，不会伪造成功。
- 本地验收可设置 `MALL_PURCHASE_MOCK_ONLINE_ENABLED=true` 使用 `MALL_MOCK` 渠道；只接受 `CARD`，创建后为待支付，`POST /app/purchase-online-collections/orders/{orderNo}/{collectionId}/mock-success` 仅对 Mock 交易模拟最终成功。H5 在收款响应标识 `provider=MALL_MOCK` 时会复用已有待支付尝试并自动调用该接口入账；该行为沿用真实入账和唯一键，但不是生产回调验签，不能用于生产或冒充供应商验收。
- H5 新页面已完成预约/到店码、全款确认、交付确认，以及版本化授信资料、身份验证、方案确认、合同签署和首付编排；旧分期页面保持原语义。
- 商城规范 MySQL、PostgreSQL 全量初始化脚本已同步新表；Oracle 全量脚本和生产级监控告警、预发布真实拓扑、人工客服与门店操作演练仍待完成，不能以 H2/Mock 通过宣称生产验收完成。

## 全款收款操作与本地验收

- 客户只能查询本人流程订单、收款和退款；员工登记线下收款需授权门店，取消/关闭由客户本人发起，线上退款由 `store:collection:refund` 授权员工登记，客户只能按原退款单恢复。所有请求号在订单范围内幂等。
- 证据只保存受控引用或摘要，不保存原始证件、支付报文或取件明文日志。到店码仅保存哈希；交付保存领取码校验结果、领取人、商品标识、配置版本和证据引用。
- 本地 H2 走查已完成：现金全款登记并由客户确认、全额退款后取消/关闭；Mock 线上全款成功入账、重复成功保护、Mock 线上退款一次成功；客户拒绝线下后同订单新建 Mock 线上并成功。数据库中流程、订单、收款、退款和交付分别核验，没有把 Mock 成功记入信贷支付。

## 履约配置、证据与异常处置

- 履约配置由 `/store/workbench/fulfillment-profiles` 查看、创建、启用和停用；新版本默认停用，缺必需材料不能启用。交付按 GOODS > CATEGORY > DEFAULT 选择已启用配置，并把配置编码、类型和版本快照写入交付事实。
- 手机使用 `STANDARD`：领取凭证必须与订单取货码一致，领取人必填，IMEI/序列号数量必须覆盖交付数量，客户本人 H5 确认后才成交。手机流程不要求 VIN 或车辆影像。
- 车辆使用 `VEHICLE`：流程订单保存约定 VIN；交付登记时 VIN 必须匹配，紧急联系人、授权确认和车辆影像等证据引用必须齐备，客户本人确认后才成交。缺 VIN、缺证据或未确认授权均拒绝登记。
- 本地样例走查结果：手机全款在最终收款成功且客户确认交付后流程为 `WON`；手机分期在首付成功、客户接受方案、合同签署生效并确认交付后订单进入 `DISBURSING`、仅生成一笔 `LOAN_REQUESTED`，放款最终成功并带回借据号后流程 `WON`；车辆样例在完整车辆证据并确认交付后 `WON`。旧工作台直接交付、直接完成及旧取消入口对流程订单均拒绝，不改变状态或产生出库/用信。
- 已交付后放款最终拒绝进入 `EXCEPTION/DELIVERED_LOAN_REJECTED`，流程仍 `ACTIVE`，不回补库存；后续只能登记异常处置，不得重新打开已成功收款、已确认交付或已生效合同。当前版本对补款、退货退款处置只提供事实基础，没有完整的异常工单和人工审批闭环，生产启用前必须补齐并演练。
- 异常处置事实通过 `POST /store/workbench/purchase-processes/{processNo}/exceptions/{orderNo}/dispositions?type=TOP_UP|RETURN_REFUND&evidenceRef=...` 登记到流程时间线；只允许授权门店对异常待处理流程登记，不改变库存、原收款、交付或合同。
- 门店工作台浏览器端到端已验证：真实错误提示展示、失败后使用同一稳定请求号重试、订单成功后按钮禁用防止重复下单、刷新后恢复流程号/订单号及验证状态，以及 375px/桌面视口无溢出和 Axe 严重/致命无障碍违规为零。

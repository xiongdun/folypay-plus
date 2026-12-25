# Design

- `InstallmentJourneyServiceImpl.getJourney(mallOrderNo, customerId)`：
  - 先按 `mall_user_id = customerId` 查询版本化申请；未命中再按旧版 `customer_id = customerId` 查询。
  - 版本化申请（`mallUserId != null`）返回最小归属投影：`mallOrderNo`、`creditApplyNo`、`customerId = mallUserId`、`creditCustomerId = apply.customerId`、状态字段；不进入旧版合同/身份明细查询，避免内部客户 ID 不一致。
  - 旧版申请继续返回原有完整旅程投影，并补充 `creditCustomerId = apply.customerId`。
- `AppInstallmentFileService.upload`：
  - 归属校验仍使用 `LoginHelper` 的商城客户 ID 与 `journey.customerId` 比较。
  - 对象键与默认 `documentHash` 改用 `journey.creditCustomerId`（缺失时回退商城客户 ID），保证与身份验证 `readIdentityEvidence` 使用的信贷内部客户 ID 前缀一致。
- 跨客户、跨订单上传仍被拒绝，不扩大任何权限边界。

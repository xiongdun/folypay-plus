# Proposal

## Why

版本化分期授信申请的 `credit_apply.customer_id` 保存信贷内部自然人客户 ID，商城客户 ID 保存在 `mall_user_id`。客户 H5 上传证件影像时，`resource` 服务使用登录态商城客户 ID 调用信贷旅程查询归属；旧旅程只按 `customer_id` 查询，返回空并拒绝上传为「商城订单或客户归属不匹配」。同时影像受控目录必须使用信贷内部客户 ID，才能被后续 OCR/活体/人脸验证按同一前缀读取。

## What Changes

- 信贷旅程查询同时按版本化 `mall_user_id` 与旧版 `customer_id` 匹配归属；版本化申请返回商城客户 ID 作为 `customerId`，并新增 `creditCustomerId` 字段返回信贷内部客户 ID。
- 资源上传服务仍以登录商城客户 ID 校验订单归属，但影像对象目录前缀与默认证件指纹使用信贷内部客户 ID，与身份验证读取前缀保持一致。
- 旧版分期订单继续使用原客户 ID 语义，保持不变。

## Capabilities

### Modified Capabilities

- `mall/installment-journey`: 补充版本化分期订单影像上传的归属匹配与受控存储命名空间要求。

## Impact

- API：`RemoteCreditJourneyVo` 新增 `creditCustomerId`。
- 后端：`InstallmentJourneyServiceImpl`、`AppInstallmentFileService` 及对应单元测试。
- 需重新安装 `folypay-api-credit` 并重启 `folypay-credit`、`folypay-resource`。

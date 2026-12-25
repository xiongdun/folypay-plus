# Design

- `PurchaseCreditJourneyService.prepare(order, bo, validateProfile)` 增加校验开关：
  - `saveDraft` 调用时 `validateProfile=false`，保留请求结构校验及订单字段覆盖（金额、币种、期限、商品、商品名、首付），跳过 `InstallmentProfileValidator.validate`，允许客户保存部分资料。
  - `submit` 仍调用完整 `profileValidator.validate`，确保正式提交前完成墨西哥手机号、CURP/RFC/INE、CLABE、联系人和影像授权校验。
- `VersionedCreditGrantServiceImpl.saveDraft` 继续校验订单商业条款一致并生成新草稿版本，不冻结版本、不触发风控。
- 前端 `credit.vue`：
  - 增加 `cleanDraftValue` 递归清理空字符串字段，避免未填写的日期等空串在反序列化时失败；保留布尔 false 和数值 0。
  - `saveDraft` 直接调用保存接口，不跑完整 `validateInstallmentApplication`；成功用全局 `ElMessage` 和页面 alert 同时提示，表单不完整时保持表单页，完整时进入身份验证步骤。
  - `prepare` 用于正式提交校验；失败时将字段路径映射为表单标签、错误码映射为 i18n 文案，显示全局错误提示并滚动顶部。

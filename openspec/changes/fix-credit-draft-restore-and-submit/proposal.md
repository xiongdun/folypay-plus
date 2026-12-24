# Proposal

## Why

版本化分期授信页保存的草稿只写入信贷版本表，没有读取接口，客户退出后重新进入只能看到空表单。客户未完成身份验证时直接点击「正式提交申请」，服务端在冻结版本前拒绝请求，但 Dubbo 把信贷侧业务异常包装成未知运行时异常，页面只显示带错误编号的 500；同时页面提交的授权类型和证据也不满足正式提交的校验要求。

## What Changes

- 新增按订单读取本人最新可编辑授信草稿的远程契约和商城接口，返回原申请号、版本与完整草稿资料。
- 授信页加载时回显已保存资料、证件上传状态和授权勾选，并保留证件上传回执中的证据 SHA-256 与证件指纹，保证恢复后仍可继续 OCR。
- 授信状态返回服务端当前要求的授权类型；页面提交时使用该类型携带明示授权及证据。
- 未完成身份验证时点击主按钮改为保存草稿并进入身份验证步骤，不调用正式提交接口；后端也在正式提交前校验身份步骤，避免误用未知异常。
- 版本化授信远程接口声明业务异常，使信贷侧 `ServiceException` 经 Dubbo 返回后可展示具体原因，而不是通用错误编号。
- 正式提交在冻结版本前校验请求中的目标授权类型、告知版本、明示授权方式、时间和证据，资料落库后再确认数据库内授权有效。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `mall/installment`: 补充版本化授信草稿回显、身份验证前置引导和当前授权类型提交要求。

## Impact

- 信贷 API：`RemoteCreditService`、`RemoteCreditDraftVo`、`RemoteCreditGrantStateVo`、`DocumentInfo`。
- 信贷服务：最新草稿查询、正式提交授权校验与身份验证门禁。
- 商城服务：`GET /mall/app/purchase-credit/{orderNo}/draft`、提交前身份步骤校验。
- 前端：`plus-ui/src/shop/purchase/views/credit.vue`、`api.ts`、`types.ts`、`i18n.ts`、`installment/model.ts` 及单测/E2E。

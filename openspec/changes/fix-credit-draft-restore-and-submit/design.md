# Design

- 草稿读取由信贷侧 `getLatestDraft(mallOrderNo, customerUserId, creditApplyNo)` 校验订单、客户和申请归属后返回最新 `DRAFT` 版本的 `payloadData`；非草稿状态或不存在时返回空。商城接口只把当前登录用户 ID 与本人订单的 `creditApplyNo` 传入，不接受前端指定客户或申请归属。
- 草稿响应使用 `RemoteCreditDraftVo`，包含 `applyNo`、`mallOrderNo`、`version`、`status` 和完整 `RemoteApplyMessage`。前端恢复时以空表单为默认值合并历史资料，继续只接受 `oss://credit/identity/` 受控证件引用；恢复的证件回执带 `evidenceSha256` 与 `documentHash`，用于后续 OCR、活体及人证请求。
- 版本化草稿和正式提交的报文都需要保留受控上传回执指纹，因此在 `DocumentInfo` 增加两个可选字段；业务表落库仍只使用原有证件字段，不改变其持久化结构。
- `getGrantState` 增加 `requiredConsentType`，值来自 `credit.identity.required-consent-type`。前端勾选授权并保存草稿或提交时，以该类型生成 `EXPRESS` 授权、告知版本 `v1`、当前时间和复选框证据；服务端提交前先校验请求中的授权要素，再随正式资料一起持久化，随后校验数据库中的有效授权。
- 商城 `submit` 在调用保存草稿和冻结版本前检查当前 `nextStep` 必须为 `SUBMIT`；前端在 `nextStep` 尚未到达 `SUBMIT` 时把主按钮改为「保存并验证身份」，走既有完整草稿保存与身份验证流程。已通过身份验证并返回 `SUBMIT` 的草稿仍由客户点击后正式提交。
- `RemoteCreditService` 的版本化授信方法声明 `throws ServiceException`。Dubbo 的 `ExceptionFilter` 对接口签名声明的异常保留原类型，使商城全局异常处理返回信贷侧业务提示；未声明的未知运行时异常仍由全局处理隐藏细节并保留错误编号。

## Testing

- 信贷单测覆盖最新草稿载荷恢复、缺少必需授权时禁止冻结版本。
- 商城单测覆盖按归属读取草稿、身份验证未完成时提交不保存也不冻结版本。
- 前端单测覆盖草稿默认值合并、损坏草稿/不安全引用处理、上传指纹随报文保留；E2E 覆盖返回页回显及完成身份后正式提交的授权类型和证据。

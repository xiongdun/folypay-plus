# Tasks

- [x] 1.1 `RemoteCreditJourneyVo` 增加 `creditCustomerId`；`InstallmentJourneyServiceImpl.getJourney` 支持版本化 `mall_user_id` 查询并返回归属与内部客户 ID，保持旧版查询兼容
- [x] 1.2 `AppInstallmentFileService` 使用 `creditCustomerId` 作为受控影像目录前缀与默认证件指纹命名空间
- [x] 1.3 补充信贷旅程与资源上传单元测试，并校验 OpenSpec 变更

# Tasks

## 1. 进件报文契约（folypay-api-credit）

- [x] 1.1 定义 `RemoteApplyMessage` 及嵌套分区 DTO（header/applyInfo/customerInfo/addresses[]/employments[]/banks[]/documents[]/device/buro），加 Bean Validation 注解，`mvn -pl folypay-api/folypay-api-credit compile` 通过
- [x] 1.2 在 `RemoteCreditService` 新增 `applyCredit(RemoteApplyMessage)` 方法与 `RemoteApplyResult`（applyNo/customerId/applyId/受理状态），编译通过

## 2. 数据表与领域模型（folypay-credit）

- [x] 2.1 编写 DDL：`customer_info`、`credit_apply_payload`、`credit_customer_employment/address/bank/document/device/buro`，含 `document_number` 唯一索引、幂等键唯一索引、敏感列（已写入 script/sql/ry-credit.sql；库中执行待有库环境）
- [x] 2.2 改造 `credit_customer` 为业务档案头（apply_id + customer_id + kyc_level/buro_score/process_status/biz_status），旧宽表字段保留过渡期
- [x] 2.3 为各新表生成 domain/bo/vo/mapper（继承 `BaseEntity`、敏感字段 `@EncryptField`、`@TableLogic delFlag`），编译通过
- [x] 2.4 新表领域映射结构校验通过（表名/敏感字段加密/逻辑删除/Mapper继承，见 DomainMappingTest；真实库 CRUD 与加解密执行待有库环境）

## 3. 进件受理服务

- [x] 3.1 实现进件幂等校验（按 seqNo/partnerReqNo 查重，重复返回首次受理结果），单元测试覆盖重复提交场景
- [x] 3.2 实现自然人复用/建档（按 document_number 查 `customer_info`，存在复用 customer_id、不存在新建），单元测试覆盖两种场景
- [x] 3.3 实现原始报文 JSON 快照落库 `credit_apply_payload`，可按 apply_id 查询原文，单元测试通过
- [x] 3.4 实现报文拆解分类型落库（工作/地址/银行/影像/设备/征信 + 统一冗余 customer_id/document_type/document_number/customer_name），单元测试校验各分区落库与冗余字段
- [x] 3.5 落库完成后触发 LiteFlow `credit_audit_chain`（单元测试验证触发点；真实链路执行见 6.1 端到端）

## 4. 进件入口

- [x] 4.1 `RemoteCreditServiceImpl` 实现 `applyCredit`，调用进件受理服务并返回 `RemoteApplyResult`（委托单元测试通过）
- [x] 4.2 新增 REST 进件控制器（经网关路由），接收报文调用受理服务并返回 applyNo/customerId，接口测试覆盖成功与参数校验失败场景

## 5. 历史数据迁移

- [ ] 5.1 历史 `credit_customer` 按证件号码去重回填 `customer_info`，工作/地址/银行/影像/设备字段下沉到对应明细表，迁移后抽样校验数据一致

## 6. 端到端集成验证

- [ ] 6.1 全链路验证 REST→网关→Dubbo→分类型落库→原始报文快照→审批链，确认同一证件二次进件复用 customer_id 且生成独立业务快照

## Workflow follow-up

- 满足项目评审要求后归档该变更，并核对归档结果。

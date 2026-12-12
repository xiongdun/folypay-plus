# Tasks

## 1. 基础设施与数据源接线

- [x] 1.1 新建 credit 独立业务库，按 `script/sql/postgres` 标准编写建表脚本（含 10 核心表 + 5 留痕表，字段见 design.md D2，含 `partner_req_no`、`credit_contract_id`、`bill_no`、`version`），并提供 MySQL 版本；验证脚本在空库执行成功、表与注释齐全。
- [x] 1.2 `folypay-credit/pom.xml` 接入 `common-mybatis`，`script/config/nacos/folypay-credit.yml` 配置 `spring.datasource.dynamic`（参考 `folypay-system.yml`）；验证 credit 服务启动且数据源就绪。
- [x] 1.3 在 Nacos 配置信贷字典（产品类型、流程/业务状态、还款方式、还款渠道、额度变动类型、催收方式）；验证字典在接口返回可用。
- [x] 1.4 按 design.md D1 建立 credit 包结构与状态枚举（enums），对齐 system 命名；验证模块编译通过。

## 2. 产品与客户域

- [x] 2.1 实现 credit_product 的 entity/bo/vo/mapper/service/controller CRUD 与上下架；验证产品增删改查、上下架接口可用，权限 `credit:product:*` 生效。
- [x] 2.2 实现 credit_customer 的 CRUD、KYC 流程/业务状态、CURP 唯一校验、CLABE 18 位校验、证件/手机号/银行账号加密与脱敏；验证进件、重复 CURP 拦截、详情脱敏。
- [x] 2.3 产品与客户域单元/接口测试通过（覆盖唯一校验、格式校验、脱敏、状态机）。

## 3. 授信域（grant）

- [x] 3.1 实现 credit_apply、credit_contract、credit_line 的 entity/mapper/service/controller；验证授信申请、合同、额度查询接口。
- [x] 3.2 实现授信双状态机，审批通过生成授信合同并开立额度账户；验证"审批拒绝=流程成功+业务拒绝"与"异常=流程失败可重试"两种路径。
- [x] 3.3 实现 credit_line 的 `version` 乐观锁与 credit_line_log（含变更原因与前后快照）；验证并发占用不超额、每次变动留痕。
- [x] 3.4 授信域测试通过（状态机、额度占用/释放/冻结、并发）。

## 4. 用信域（loan）

- [x] 4.1 实现 loan_apply、loan_contract 的 entity/mapper/service/controller，`bill_no`（借据号）与 `contract_no`（合同编号）分离，并冗余 `credit_contract_id`；验证按授信合同可查出全部借据。
- [x] 4.2 实现用信双状态机与放款流程：审批通过→放款→生成借据→占用额度→记额度流水；验证放款异常可重试且不占用额度。
- [x] 4.3 用信域测试通过（超可用额度拦截、编号唯一、放款与额度联动）。

## 5. 还款域（repayment）

- [x] 5.1 实现 repay_schedule、repay_apply、repay_record 的 entity/mapper/service/controller；验证还款相关查询接口。
- [x] 5.2 在 `core` 实现计息与还款计划生成引擎，支持等额本息、等额本金、先息后本、随借随还；验证四种方式计划正确、两位小数与末期尾差处理。
- [x] 5.3 实现核销引擎（费用→罚息→利息→本金顺序冲抵）、还款流水、扣款与核销分离、循环额度恢复与结清；验证扣款成功未核销不动账、核销后更新计划与额度。
- [x] 5.4 实现逾期判定与罚息计算；验证到期未还转逾期并累计罚息。
- [x] 5.5 还款域测试通过（计划生成、核销顺序、结清、逾期）。

## 6. LiteFlow 可配置审批与审计留痕

- [x] 6.1 按 design.md D4 定义各环节 chain（el.xml）与 component 节点（ocr/kyc/blacklist/buro/antiFraud/risk/creditLimit/lineCheck/loanRate/payment/repayPlan/lineOccupy/writeOff/lineRelease/settle/overdue/collection 等）；验证各 chain 可按节点执行。
- [x] 6.2 实现 LiteFlow 全局监听器，在每个节点前后自动写入 flow_node_log（入参/出参/结果/耗时/失败原因）；验证节点执行留痕完整。
- [x] 6.3 实现 approve_log、biz_status_log、collection_record 留痕与按单据号的审计回放接口；验证可回放节点/审批/额度/状态/催收全链路。
- [x] 6.4 验证流程节点可配置（关闭/调整节点无需改业务代码）且留痕体系测试通过。

## 7. 外部接口模拟与全链路联调

- [x] 7.1 定义支付、风控、征信接口与本地模拟实现（支付：放款/扣款；风控：授信/用信决策；征信：Buró 评分），预留真实通道扩展点；验证模拟实现可替换且不影响领域模型。
- [x] 7.2 全链路联调：进件→KYC→授信→额度生效→用信→放款→还款计划→还款核销→额度恢复→结清，以及逾期→催收；验证端到端业务闭环与账务一致。

## 8. Dubbo 契约与集成验证

- [x] 8.1 扩展 `folypay-api-credit` 远程契约（如额度查询、借据查询）并在 credit/dubbo 实现；验证跨服务经 Dubbo 调用成功、带降级。
- [x] 8.2 端到端集成验证：网关路由到 credit、权限校验、全生命周期接口可用；输出集成验证结果。

## Workflow follow-up

- 前端 plus-ui 信贷管理页面（产品/客户/授信/用信/还款/贷后/审计）在后续 change 中实现。
- 满足项目评审要求后归档本 change，并验证归档结果。

# Proposal

## Why

`folypay-risk` 当前只有健康检查和 Dubbo 连通性方法，实际授信链仍由 credit 内部的 Mock 与固定 `PASS` 节点完成，既未调用独立风控服务，也没有变量、规则、模型和版本级决策证据。需要将该占位实现迁移为可解释、可回放、可灰度、可持续运营的风险决策平台，同时保留 credit 已有的授信、额度、放款、还款和催收账务能力。

## What Changes

- 建立 risk 独立数据库、领域分层、管理接口和 Dubbo 决策契约，提供授信、支用、调额及贷后场景的统一风险决策。
- 以 LiteFlow 承载稳定技术主链，以数据库版本化的决策表和 DAG 承载业务策略，支持发布审批、影子运行、灰度、回滚和冠军—挑战者实验。
- 建立变量字典、变量版本、变量集、血缘、时点约束、离线与在线计算及外部数据源调用治理。
- 建立模型登记、独立验证、制品哈希、推理、监控、退役和样本标签体系；首期支持结构化规则与评分卡，PMML 和复杂模型按阶段扩展。
- 建立不可变决策证据链，记录请求、变量快照、规则命中、模型调用、执行节点、版本、降级与人工干预，支持解释查询和确定性回放。
- 建立风险名单、人工复审、贷后风险事件、预警、处置建议和执行回执闭环；risk 不直接修改 credit 业务表。
- 将 credit 的进件落库事务与风险执行解耦，使用本地事务、业务幂等、Outbox 和结果对账替代跨服务强事务。
- credit 继续执行最终授信、合同、额度、放款、还款、逾期和催收动作，并保存 risk 决策关联与摘要。
- 增加 risk 管理端页面、菜单、权限、字典、监控和 MySQL/PostgreSQL 数据库脚本。
- 首期不引入 RocketMQ/Kafka、Flink、图数据库、Drools 或 LLM 自动授信；Mock 风控仅限明确的非生产配置。

## Capabilities

### New Capabilities

- `risk/decision`: 统一风险决策入口、业务幂等、场景上下文、处理状态、四档路由、最终结果、版本绑定和跨服务结果恢复。
- `risk/strategy`: 风险名单、结构化规则、决策表、策略 DAG、版本、发布审批、影子运行、灰度、回滚和实验治理。
- `risk/variable`: 变量定义、版本、变量集、血缘、时点正确性、缺失语义、离在线一致性和外部数据源调用治理。
- `risk/model`: 模型登记、验证、制品、推理、监控、退出以及样本和表现期标签管理。
- `risk/review`: 风险人工复审任务、领取、双人复核、人工推翻、补件和最终风险结论。
- `risk/postloan`: credit 风险事件接入、行为评估、风险预警、处置建议、credit 执行回执和处置闭环。
- `risk/evidence`: 决策证据持久化、不可变最终结果、完整版本信息、解释查询、确定性回放、归档与审计。

### Modified Capabilities

- `credit/intake`: 进件落库与风险执行分离，风险拒绝或技术异常不得回滚已受理进件，并通过 Outbox 保证待决策请求可恢复。
- `credit/grant`: 根据 risk 的通过、拒绝、人工和补件路由驱动授信双状态机，保存决策关联并仅在最终通过后生成合同和额度。
- `credit/loan`: 用信及放款前接入 risk 决策，保持额度校验和放款账务职责，并支持风险决策关联与结果恢复。
- `credit/repayment`: 在还款核销、逾期和结清本地事务提交后产生可靠风险事件，供 risk 计算行为特征和表现期标签。
- `credit/collection`: 在催收结果登记后产生可靠风险事件，供 risk 优化催收评分和预警策略。
- `credit/audit`: 信贷全链路审计查询关联 risk 决策编号及风险证据入口，区分信贷业务留痕与风险决策留痕。

## Impact

- 新增 `folypay-modules/folypay-risk` 的 domain、mapper、service、core、liteflow、job、event、controller 和测试代码。
- 扩展 `folypay-api/folypay-api-risk` 的远程决策与事件契约；增加 risk 独立数据源和数据库脚本。
- 最小化修改 `folypay-credit` 的风控适配器、LiteFlow 节点、进件事务边界、双状态机回写、风险事件 Outbox 和审计关联。
- 扩展 `folypay-api-credit` 的风险处置执行契约；跨服务写入保持业务幂等，不启用 Seata 强事务。
- 增加 `common-mybatis`、`common-liteflow`、`common-job`、`common-encrypt`、`common-sensitive`、按需 `common-oss` 等依赖。
- 修改 Nacos、网关业务路由配置、菜单权限、字典及 `plus-ui` 的 risk 页面和 API；`/risk/health` 继续保持探活用途。
- 现有 `RemoteRiskService` 尚无业务消费方，本次扩展不构成已知外部兼容破坏；生产环境不得将调用异常降级为 Mock 通过。

## 功能收口与环境验收移交

本变更按功能与离线验证范围收口。任务 10.3 的真实依赖压测和 10.5 的影子/灰度验证移交 `verify-migrated-business-environments` 的 2.4、2.5，原验收内容继续有效且当前未执行。第 5、10、11 节其余在线纠偏、离线集成、回放、安全和最终校验任务仍属于本变更，不得随环境任务移交。

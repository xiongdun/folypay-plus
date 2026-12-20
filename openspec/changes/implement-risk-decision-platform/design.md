# Design

## Context

当前项目采用 Java 21、Spring Boot、Dubbo、Nacos、MyBatis-Plus、Redis、LiteFlow 和 SnailJob 等既有技术栈。`folypay-risk` 仅有 `/health` 与 `ping()`，没有数据源和业务分层；`RemoteRiskService` 尚无业务消费方。

`folypay-credit` 已具备进件、客户、授权、产品、授信合同、额度账户、借据、放款、还款、核销、逾期和催收能力。其 `RiskService` 端口没有真实调用方，`RiskComponent` 仍固定写入 `PASS`，`credit_apply.risk_score/risk_result` 没有真实回写。进件目前在本地事务内同步执行审批链，风险异常会回滚进件；credit 的五条 LiteFlow 链只有授信进件链存在调用，且 LiteFlow 配置需要显式核查和补齐。

本设计遵循现有 `domain/bo/vo + mapper + service/impl + controller` 分层，复杂计算放入 `core`，跨服务仅通过 `folypay-api-*` 契约，不跨模块访问 Mapper 或数据表。需求行为见 `specs/risk/**` 与 `specs/credit/**`。

## Goals / Non-Goals

**Goals:**

- 将 credit 的 Mock 风控替换为真实 risk 服务调用，形成可恢复、可解释、可回放的决策闭环。
- 在同一 risk 服务内承载决策、策略、变量、模型、复审、证据和贷后风险运营，避免新增过多微服务。
- 复用 credit 的授信、额度、放款、还款和催收实现，明确风险建议与信贷副作用的边界。
- 首期仅依赖项目已有基础设施，使用本地事务、Outbox、SnailJob 和幂等契约实现可靠性。
- 保留 MySQL/PostgreSQL 双脚本、双状态机、权限、操作日志、敏感数据保护和前后端约定。

**Non-Goals:**

- 不在 risk 重建客户主档、产品、授信合同、额度账本、借据、还款计划、核销或催收作业。
- 不通过 Seata 将 credit 与 risk 包成一个跨服务强事务，不在 Dubbo 异常时默认返回通过。
- 首期不建设通用流计算平台、图数据库、图神经网络、自动模型晋级或 LLM 自动授信。
- 不将完整征信原文和敏感行为明细复制到 credit 的审计摘要中。
- 不在本次规划变更中修改业务代码；代码实施由后续 apply 阶段按 tasks 执行。

## Decisions

### D1 服务边界与防腐层

credit 保留 `RiskService` 作为内部防腐端口，新增基于 Dubbo 的真实实现，Mock 实现仅由明确的开发或测试配置启用。risk 的 `RemoteRiskServiceImpl` 负责远程对象转换和调用应用服务，不承载规则细节。

risk 的远程请求使用 risk 自己定义的上下文对象，由 credit 在调用前构造申请、客户、设备、财务、授权、授信和额度快照。主决策链路不由 risk 反向逐笔查询 credit，以避免 `credit -> risk -> credit` 的循环等待和版本漂移。

贷后处置是独立命令链：risk 只产生处置建议或经批准的动作请求，credit 通过扩展后的远程契约执行冻结、解冻、额度调整或催收动作，并以相同 `actionRequestId` 返回回执。

**理由：** 保留现有扩展点，避免跨服务共享 Entity，同时使主链路数据时点明确。

**备选：** risk 主链路按需调用 credit 查询数据。否决，因为会增加循环依赖、远程调用次数和同一决策内数据不一致。

### D2 risk 模块分层与依赖

采用以下包结构，不引入新的领域分层框架：

```text
com.folypay.risk
├── controller
├── domain/{bo,vo}
├── mapper
├── service/impl
├── core/{decision,strategy,rule,variable,model,datasource}
├── liteflow/decision
├── enums
├── job
├── event
└── dubbo
```

新增依赖按实际使用引入：

- `common-mybatis`：独立 risk 数据源、BaseMapperPlus、QueryBuilder 和事务。
- `common-liteflow`：稳定技术主链。
- `common-job`：Outbox 补偿、离线变量、预警和样本成熟任务。
- `common-encrypt`、`common-sensitive`：敏感字段与展示保护。
- `common-oss`：大报文、模型制品和归档文件，按需引入。
- 已有 `common-redis`、`common-push`、`common-log`、`common-security` 直接复用。

**理由：** 与 credit 和 system 的真实代码结构一致，减少学习和维护成本。

**备选：** 按每个风险子域拆成独立微服务。否决，当前业务量级和团队边界不需要增加部署与分布式事务复杂度。

### D3 两层编排而非两套业务引擎

LiteFlow 只承载稳定的技术主链：

```text
decisionInit -> requestValidate -> versionResolve -> variablePrepare
             -> strategyExecute -> decisionArbitrate -> evidencePersist
```

业务策略由 risk 内部 `StrategyExecutor` 执行数据库中的不可变 DAG。节点类型包括规则集、决策表、评分卡、模型、额度、定价和子策略。版本发布时将 JSON 定义编译为不可变运行对象并计算哈希；在线请求按版本缓存获取，不逐笔解析配置。

规则采用结构化条件树和固定操作符，金额使用 BigDecimal，时间比较显式使用决策时点。首期不开放 SQL、SpEL 或任意脚本。未来确需复杂表达式时，必须通过独立安全评审和函数白名单扩展。

**理由：** LiteFlow 复用项目已有能力，业务策略又需要数据化版本、灰度和回放；两者职责不同，不把频繁变化的业务规则写回 XML。

**备选：** 完全使用 LiteFlow XML 承载所有业务策略，或引入 Drools。前者不满足灵活版本治理，后者增加规则学习、运行和安全复杂度，均不作为首期方案。

### D4 决策契约与状态机

扩展 `RemoteRiskService`：

- `evaluate(RemoteRiskDecisionBo)`：执行或恢复决策。
- `getDecision(sceneCode, requestId)`：按业务键查询当前状态或最终结果。
- `ingestEventBatch(List<RemoteRiskEventBo>)`：可靠接收 credit 风险事件并返回逐项接收回执。

远程结果包含 `decisionId`、`processStatus`、`riskResult`、`finalFlag`、评分、风险等级、建议额度、建议定价、原因码、版本、降级和耗时。

risk 使用以下语义：

- `PASS/REJECT + finalFlag=Y`：最终业务结论。
- `MANUAL/SUPPLEMENT + finalFlag=N`：中间路由，不能使 credit 合同或借据生效。
- 技术失败：`processStatus=FAIL`，不得伪造 `REJECT`。
- 必要数据未返回：处理中或等待数据，最终标记为假。

人工复审沿用原 `decisionId`，最终结果通过 `getDecision` 或经批准的最终结论通知恢复。需要重新评估的新业务请求使用新 `requestId` 并关联原决策。

**理由：** 与 credit 已有双状态机一致，明确区分处理失败、业务拒绝和中间路由。

**备选：** 将 `PROCESSING` 也作为风险结果。否决，处理进度和业务结论必须分离。

### D5 进件、决策与回写的一致性

授信主流程拆成三个本地事务：

1. credit 进件事务：保存申请、客户、授权、原始报文及 `credit_outbox_event`，提交时业务状态为申请中。
2. risk 决策事务：以 `(sceneCode, requestId)` 唯一约束建立或恢复决策，保存必要证据、最终结果和 `risk_outbox_event`。
3. credit 回写事务：按 `decisionId` 幂等更新风险摘要，并根据路由完成授信生效、拒绝或等待。

事务提交后可即时触发风险请求以降低时延，SnailJob 扫描 Outbox 作为补偿。即时触发和补偿可能并发，业务唯一约束和消费者去重负责消除重复。

credit 回写失败时通过 `getDecision` 获取同一最终结果；不得在未知状态下改为 Mock 通过。自动授信生效由产品级风险路由配置控制，默认需要人工生效，只有明确批准自动生效的产品才能在最终通过后直接生成合同和额度。

**理由：** 当前 Seata 未启用，且外部数据调用不应占据数据库事务；本地事务加可恢复状态比跨服务强事务更可控。

**备选：** 进件事务内同步执行完整风控。否决，因为外部超时、规则拒绝和证据异常会回滚已受理进件。

### D6 决策证据与确定性回放

最终结论返回前，risk 本地事务至少保存：

- `risk_decision` 主记录和最终结果。
- 必要 `risk_decision_feature`、`risk_decision_rule_hit`、`risk_decision_model`。
- 请求摘要、快照 URI/哈希和全部版本指针。
- 待发布的 `risk_outbox_event`。

大型原始报文和模型完整输入可加密写入 OSS，但 URI、哈希、密级和必要摘要必须与最终结论同事务保存。监控、通知和检索副本允许异步，不作为唯一证据来源。

回放分为解释查询和确定性重算。确定性重算使用原变量值、策略制品、模型制品和兼容引擎版本；若历史制品无法加载，返回明确差异，不得静默使用当前版本替代。

**理由：** 先响应后补证据可能出现客户已得到结论而系统无任何依据，不能满足回放目标。

**备选：** 所有大字段同步写数据库或所有证据完全异步。前者影响在线性能，后者破坏证据完整性，均采用分层折中。

### D7 变量、规则与模型执行

变量解析器按 `CONTEXT`、`DERIVED`、`EXTERNAL`、`REDIS`、`OFFLINE`、`MODEL` 分类实现。每次决策固定变量集和离线数据版本；变量快照保存 `eventTime`、`availableTime`、变量版本、来源和缺失原因。

Redis 仅作为加速和近线状态存储，业务事件表为可重建来源。频次事件以 `eventId` 去重；双 Buffer 保留至少两个完整批周期。决策开始后缓存键必须包含已固定版本，禁止执行中途读取新的指针。

模型通过内部 `ModelExecutor` SPI 隔离。首期实现配置化评分卡和测试执行器，PMML 在引入实际模型时实现，制品存 OSS 并校验哈希。模型晋级必须由审批驱动，不允许监控任务自动替换冠军。

**理由：** 防止特征穿越、离在线口径不一致和重试重复计数，同时避免首期绑定过多模型运行时。

### D8 数据模型与并发约束

建立独立 risk 数据源，公共审计字段、主键、状态字典和金额精度沿用现有脚本标准。核心表如下：

| 分组 | 表 |
|---|---|
| 决策证据 | `risk_decision`、`risk_decision_payload`、`risk_decision_node`、`risk_decision_rule_hit`、`risk_decision_feature`、`risk_decision_model` |
| 策略 | `risk_strategy`、`risk_strategy_version`、`risk_strategy_node`、`risk_strategy_release`、`risk_experiment` |
| 变量 | `risk_variable`、`risk_variable_version`、`risk_variable_lineage`、`risk_variable_set`、`risk_variable_set_item`、`risk_variable_offline_value` |
| 名单与数据源 | `risk_list_entry`、`risk_datasource_log` |
| 人工复审 | `risk_review_task`，必要时增加 `risk_review_action` 保存多步意见 |
| 贷后 | `risk_event`、`risk_alert`、`risk_action` |
| 模型样本 | `risk_model`、`risk_model_version`、`risk_model_validation`、`risk_sample`、`risk_sample_label`、`risk_y_def` |
| 可靠性 | `risk_outbox_event` |

`risk_decision` 的关键约束：

- `(scene_code, request_id)` 唯一。
- `(biz_type, biz_id)`、`(customer_id, create_time)` 建索引。
- `process_status`、`risk_result`、`final_flag` 分列。
- 保存 `strategy_version`、`release_id`、`variable_set_version`、`offline_data_version`、`engine_version`、`request_hash`、`degrade_code`。
- 多模型版本只保存在 `risk_decision_model`，不拼接在主表字段中。
- 节点和调用明细包含 `attempt_no`，最终结论通过状态条件更新只允许一次。

credit 最小字段扩展：`credit_apply` 和 `loan_apply` 增加 `risk_decision_id`、必要原因摘要；现有 `risk_score/risk_result` 继续保存摘要。credit 的额度余额和流水仍由 `CreditLineServiceImpl` 在本地事务维护，不在 risk 建 `lim_*` 表。

**理由：** 独立库保证服务边界，业务唯一索引比短时 Redis 防重更可靠，明细表支持多次技术尝试和多模型场景。

### D9 贷后事件与风险处置

credit 在放款、核销、逾期、结清和催收本地事务中写 Outbox。事件包含 `eventId`、`eventType`、业务关联、`occurredAt`、`schemaVersion`、`traceId` 和必要快照。risk 的 `risk_event.event_id` 唯一，重复事件返回已接收。

risk 根据事件更新风险行为视图并执行贷后策略，生成 `risk_alert` 和 `risk_action`。动作通过带 `actionRequestId` 的 credit 远程契约执行；超时先查询同一动作状态，再决定重试。信用额度余额、借据状态和催收记录只由 credit 修改。

**理由：** 避免双向数据库访问，同时允许贷后动作独立重试和对账。

**备选：** 首期引入 RocketMQ。暂缓，因为当前没有业务 MQ 生产先例；当事件量、峰值或多订阅者需求超过 Outbox 能力时再演进，事件编号和契约保持不变。

### D10 接口、安全与前端

risk 管理端沿用 `BaseController`、`R`、`PageQuery`、`PageResult`、`@SaCheckPermission` 和 `@Log`。网关已有 `StripPrefix=1`，服务内部路径不重复包含 `/risk`；只有 `/risk/health` 保留探活白名单。

权限按 `risk:decision:*`、`risk:strategy:*`、`risk:variable:*`、`risk:model:*`、`risk:review:*`、`risk:alert:*`、`risk:list:*` 划分。策略发布、模型部署、人工推翻和敏感证据访问使用独立权限。

前端按现有 Vue 3 + TypeScript 约定增加 `plus-ui/src/views/risk/**` 与 `plus-ui/src/api/risk/**`，覆盖决策详情、策略、变量、模型、复审、预警和名单。客户文案与内部原因码分离，支持墨西哥业务所需的本地化展示。

**理由：** 延续现有网关、权限和前端体系，避免把业务接口暴露为白名单接口。

### D11 性能、监控与容量口径

以日均 3 万、瞬时 15 TPS 和 30 TPS 压测作为初始容量基线，不将其写成永久业务约束。同步快速决策 P99 目标必须统计全量请求，包括外部等待、超时和降级；必要数据超出同步预算时及时进入等待状态，并另设最终决策完成 SLA。

监控覆盖：

- 全量 P95/P99、错误率、等待率、降级率、外部依赖耗时。
- 策略命中、通过分布、灰度差异和发布回滚。
- 变量缺失、新鲜度、离在线差异和分布漂移。
- 模型分布、成熟标签效果和校准。
- Outbox 积压、风险事件重复率、处置回执异常。
- 人工队列、处理时长和推翻率。

**理由：** 排除超时请求会掩盖真实长尾，单纯系统 QPS 不能代表风险决策质量。

### D12 测试策略与完成证据

- 规则与变量：类型、精度、边界、空值、时点和循环依赖单元测试。
- 策略：DAG 校验、版本不可变、影子、灰度和回滚测试。
- 契约：Dubbo 超时、重复请求、结果查询和远程对象兼容测试。
- 一致性：进件提交后故障、risk 成功后 credit 回写失败、Outbox 重复投递测试。
- 证据：跨策略和模型版本回放、证据写入失败不得返回最终结论。
- 贷后：乱序事件、重复事件、处置超时和 credit 拒绝执行测试。
- 安全：越权、脱敏、加密开关、制品哈希和操作审计测试。
- 性能：30 TPS 持续压测并注入数据源超时，统计全量请求而非仅成功快速路径。
- 验收测试必须实际被 Maven 发现和执行；整文件注释、排除测试、只有独立算法测试或历史 Surefire 报告均不能作为端到端、混沌和回放任务的完成证据。

### D13 在线决策必须执行已发布资产业务链

2026-12-18 代码核对发现，当前 `StrategyExecuteComponent` 仍只调用 `RiskAssessmentCalculator`，`DecisionVariablePreparer` 仅复制请求快照，策略发布、变量解析、模型执行和名单查询尚未进入在线主链。管理能力存在不等于在线决策已接入。

在线主链必须调整为：

```text
resolve release -> freeze versions -> resolve declared variables
                -> evaluate effective lists -> execute immutable strategy DAG
                -> invoke declared models -> arbitrate -> persist real evidence
```

固定阈值计算器只能作为有明确版本、有证据的测试执行器或经批准的降级策略，不得绕过发布路由、变量集、策略 DAG 和名单直接形成正常生产结论。缺少必需已发布资产时进入配置失败或人工路径，不得默认通过。

### D14 证据与回放必须来自真实执行

不得在没有真实规则命中时合成 `RISK_POLICY_ASSESSMENT` 命中，也不得让未执行模型的决策生成空模型证据后仍声称完成多模型验收。规则、名单、变量、模型和降级证据必须由当次实际执行产生；确定性回放须加载原策略 DAG、变量版本和模型制品，而不是再次调用固定评分计算器。

### D15 credit 编排与审计必须真实生效

credit 当前存在 LiteFlow XML、节点组件和切面，但业务服务未调用 `FlowExecutor`，`BizStatusLogService` 也缺少主链调用。按 `credit/audit` 的节点化审批和状态留痕要求，授信、用信、放款、还款和贷后链必须实际执行经批准的编排，或为明确不需编排的步骤修正规格；不得仅凭 XML 和组件存在勾选完成。

每次状态变更须持久化业务单号、前后过程状态、前后业务状态、动作、操作者、关联决策号和发生时间。异步回写、人工操作和补偿任务使用同一审计语义。

## Risks / Trade-offs

- [进件异步化增加短期状态复杂度] → 使用既有双状态机、稳定请求流水号、结果查询和 Outbox 补偿，提供明确等待与失败界面。
- [LiteFlow 与内部 DAG 形成两层概念] → LiteFlow 仅保留固定技术步骤，业务人员只接触策略 DAG，禁止在 XML 中重复配置业务规则。
- [必要证据同步写库增加时延] → 批量写入、大字段 OSS 分层、按月分区和容量压测；不得以牺牲证据完整性换取表面性能。
- [风险上下文快照造成少量数据冗余] → 只复制决策必需字段，保存哈希、敏感级别和留存策略，credit 仍是业务真相源。
- [credit 与 risk 双向远程调用增加运维依赖] → 主决策只保留 credit 到 risk；risk 到 credit 仅用于独立贷后处置命令，全部幂等且可恢复。
- [离线变量与 Redis 数据不一致] → 固定决策数据版本、事件去重、至少两个批周期回滚和定期校准。
- [现有 credit 逾期与核销数据质量影响模型标签] → 接入 B/C 卡和正式资产指标前，先完成期次关联、剩余金额、罚息和逾期状态的数据质量验证。
- [Mock 与真实结果混用] → 请求、决策记录和页面显式标记执行模式，生产启动校验禁止异常时切换 Mock 通过。
- [模型制品或许可证不满足部署要求] → PMML 实现前完成 Java 21 兼容、安全和许可证评审，评分卡作为首期可替代实现。2026-12-19 核对旧仓库与当前仓库均无实际 PMML 制品，本期按该条件不实现执行器，后续引入制品时再评审。

## Migration Plan

1. 建立 risk 数据库、配置和基础契约，保留 `/health` 与 `ping()`；提供 MySQL/PostgreSQL 脚本和回滚脚本。
2. 完成 decision、strategy、variable、evidence 最小闭环，在测试环境用真实 Dubbo 替换固定 `PASS`。
3. 将 credit 进件改为本地提交后触发，启用风险摘要回写、双状态路由和失败恢复；初期仅开启影子或测试产品。
4. 对历史进件不批量补造风险结论。迁移期间已处于申请中的单据按原请求流水号创建新决策，并记录迁移来源。
5. 上线人工复审、策略灰度和回放后，再按产品逐步启用自动通过；出现异常时关闭该产品自动生效开关或切回上一策略版本。
6. 接入贷后 Outbox、预警和处置；先只生成建议，验证回执和对账后再开启批准的自动冻结动作。
7. 模型、样本和 PMML 能力独立发布，退役版本及其制品不得随应用回滚删除。
8. 如需整体回滚，credit 可停用真实 risk 自动生效，但不得在生产异常时自动改为 Mock 通过；已有申请通过结果查询、人工处理或原策略版本完成。

## Open Questions

- 首个真实外部征信或风险数据供应商、认证方式、费用和响应 SLA 可在数据源适配器实施前确认，不改变现有契约与任务拆分。
- 各产品的自动生效额度区间、人工双人复核金额和补件期限作为产品配置数据确认，不改变本设计的状态机。
- 生产选择 MySQL 或 PostgreSQL 及具体归档存储可在部署前确定，双脚本和存储抽象保持兼容。

## 功能收口与环境验收移交

风险功能归档以在线主链纠偏、真实证据、离线集成和安全验证为前置。真实依赖 30 TPS 压测以及影子/灰度迁移移交 `verify-migrated-business-environments` 2.4、2.5，不得以离线结果代替；第 5、10、11 节其余任务必须先在本变更内完成。

灰度回滚继续采用关闭自动生效或切回上一策略版本的方式，历史制品与证据不得删除，在途申请保留查询、人工处理和补偿入口。

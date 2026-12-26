# 验证记录

执行日期：2026-12-26（Asia/Shanghai）。本记录只登记本次实际执行结果，不替代真实供应商、真实目标环境或生产发布证据。

## 13.1 端到端集成验收

本次全部相关测试均实际执行，关联的决策、合同/额度、证据链路断言分布在下列测试中：

| 验收场景 | 实际执行的测试 | 关键验证点 |
|---|---|---|
| 真实策略授信/用信与分层处置 | `FirstBatchCreditAdmissionCatalogTest`、`FirstBatchCreditAdmissionLifecycleTest`、`VersionedCreditGrantDispositionTest`、`FraudDispositionExecutionTest`、`LoanApplyServiceImplTest` | 首批变量集/A 卡/准入策略真实编译与执行；降额、低额试放、缩期、首付调整、加验、延迟放款与拒绝各自形成独立状态并保留决策关联 |
| 加验重评 | `IdentityVerificationServiceImplH2Test` | 供应商失败保留可恢复状态；加验通过/人工复核通过后触发关联重评，旧结论不推进当前版本 |
| 额度调整 | `CreditLimitAdjustServiceTest`、`RiskActionApplicationServiceTest` | 按最终风险建议额度幂等调整额度并记录原额度、新额度、原因、决策编号与流水；低于已用额度拒绝 |
| 放款前复检 | `LoanApplyServiceImplTest`、`MallLoanApplyServiceImplTest` | 额度冻结、风险结果过期、批准条件不一致和客户/合同归属不一致均阻断放款，不伪造成功 |
| 样本标签成熟 | `DecisionSampleFlowServiceTest`、`RiskSampleLabelCalculationServiceTest` | 通过/拒绝/人工/补件样本幂等回流、版本与快照关联；短贷/分期成熟口径、灰样本排除、时点穿透阻止入训 |
| 贷后自动派发 | `RiskActionApplicationServiceTest`、`PostloanStrategyServiceTest`、`RiskPostloanEventExtensionTest` | 高影响动作审批前不执行；提交后自动派发；超时原请求查询与重试不重复执行；扩展事件幂等重算 |
| 催收分案与结构化作业 | `CreditCollectionCaseServiceTest`、`CreditCollectionPromiseAndStructuredServiceTest`、`CreditCollectionPerformanceServiceTest` | 自动建案/分派、容量控制、策略版本留痕；结构化催记、承诺兑现/违约/取消与绩效下钻 |

关联一致性由 `CreditRiskDecisionServiceTest`、`DecisionEvidenceTransactionTest`、`DecisionReassessmentTest` 及上述测试共同验证：决策 ID、合同/额度/申请版本、加验指令、额度流水与风险证据均按业务键关联，技术失败保持可恢复状态且不默认通过。

## 13.2 混沌与恢复测试

| 故障场景 | 实际执行的测试 | 验证结果 |
|---|---|---|
| Outbox 投递失败重试、死信与人工重投 | `RiskOutboxDispatchServiceTest` | 指数退避、超限死信、人工重投复用事件号；未配置投递地址显式失败不标记成功 |
| risk 重启续投 | `RiskOutboxDispatchServiceTest` | 遗留发送中事件恢复续投，已成功事件拒绝重复投递 |
| 外部数据超时/熔断/缺失 | `ExternalVariableAdapterContractTest` | 超时形成明确缺失并保留调用证据，不形成技术拒绝；熔断后不再调用供应商 |
| 外部数据配额/预算超限 | `ExternalBudgetCacheDedupeTest`、`ExternalCostAccountingServiceTest` | 配额原子占用、达到上限拒绝新调用并按批准降级，缓存/去重只调用一次 |
| 模型服务超时与契约不匹配 | `RemoteModelServiceExecutorTest`、`ReleasedDecisionStrategyExecutorTest` | 超时抛出真实错误、不使用默认分数、按节点批准降级路径转人工或失败 |
| 处置超时对账与冲突 | `RiskActionApplicationServiceTest` | 原请求查询恢复、技术失败重试复用请求号、终态冲突不覆盖已成功状态、长期待执行告警 |
| 重评期间旧结果迟到 | `DecisionReassessmentTest` | 旧决策人工结论迟到被忽略，原决策不可变，仅当前有效版本推进业务 |
| credit 风险结果回写失败恢复 | `CreditRiskDecisionServiceTest`、`IdentityVerificationServiceImplH2Test` | 请求/结果哈希校验、Outbox 补偿与原业务键对账，技术失败不伪报通过 |

## 13.3 跨版本确定性回放与安全测试

| 验收点 | 实际执行的测试 | 验证结果 |
|---|---|---|
| 新处置/建议/特征/模型贡献/降级回放 | `DecisionReplayEnhancementTest`、`DecisionReplayServiceTest`、`DecisionReplayEvidenceAcceptanceTest`（历史注释文件未执行，实际以 `DecisionReplayEnhancementTest` 与 `DecisionReplayServiceTest` 为准） | 跨版本快照与历史制品回放一致；差异报告输出处置/建议/模型贡献逐项差异；退役模型仍可按原制品回放 |
| 制品篡改与缺失 | `DecisionReplayServiceTest`、`DecisionReplayEnhancementTest` | 模型/策略制品哈希不匹配、原制品缺失返回明确差异或 `REPLAY_FAILED`，不加载当前模型或当前策略冒充历史结果 |
| 加验与敏感数据越权 | `RiskManagementSecurityContractTest`、`RiskOperationsControllerSecurityTest`、`RiskInsiderControllerSecurityTest`、`FraudFeedbackControllerSecurityTest`、`RiskAlertClosureSecurityTest`、`CreditAdminSecurityContractTest` | 新增管理接口均有 `risk:`/`credit:` 显式权限、OpenAPI 与写操作日志；敏感接口受独立权限控制，匿名与无权限请求被拒绝 |
| 授权撤回 | `CreditConsentServiceImplTest`、`CreditBehaviorEventServiceTest` | 撤回时间写入且幂等；撤回/无授权/授权范围不足拒绝采集或外部调用 |
| 日志与摘要脱敏 | `CreditBehaviorParseServiceTest`、`CreditBehaviorPropertiesTest`、`RiskEncryptionContractTest`、`CreditEnhancementConfigurationTest` | 通讯录/应用/位置/通话文件只输出聚合摘要与哈希，不输出明文；配置异常不泄露密钥值 |
| 生产 Mock 拒绝 | `RiskEnhancementConfigurationTest`、`CreditEnhancementConfigurationTest`、`IdentityMockSwitchTest`、`NonProductionImplementationProfileTest`、`RiskClientModeConfigurationTest` | prod/production 启动拒绝各增强 Mock 开关；非生产须显式开启，默认关闭 |

## 13.4 决策时延预算与有界关系查询

| 指标/场景 | 实际执行的测试 | 结果与边界 |
|---|---|---|
| 全量 P99（含失败、WAITING_DATA、降级） | `RiskOperationalMetricsTest` | 全量请求进入同一计时器，失败/等待长尾进入 P99，标签可抓取 |
| 并行数据源与超预算等待恢复 | `DecisionSceneLatencyTest` | 多个 80ms 外部源并行耗时 <150ms；超预算返回 `WAITING_DATA` 且原请求恢复为最终结论；阶段耗时真实记录 |
| 关系查询有界性能 | `RelationNetworkQueryServiceTest` | 400 邻居图上按 maxNodes=20 截断且耗时 <2s，输出 `truncated=true` |
| 缓存命中与去重 | `ExternalBudgetCacheDedupeTest` | 有效期内缓存命中只调用一次外部源，更新复用次数与成本归集 |

边界：以上均为本机 JVM 离线单元/集成测试与合成数据结果，未执行真实目标环境的数据库/Redis/外部供应商压测，也不代表生产 P99 SLA 已通过；真实环境压测需在部署与供应商联调后补测。

## 13.5 数据库双脚本、灰度切换与回滚演练（本地离线）

实际执行：

- `RiskEnhancementSchemaTest`：MySQL 与 PostgreSQL 增量→回滚→重复迁移在 H2 实际执行通过；重建脚本核对新表、新字段及每表 10 条测试数据。
- `CreditEnhancementSchemaTest`：同上，覆盖 `credit_collection_assign_strategy`、`credit_collection_contact_task`、`credit_collection_contact_consent` 等新增表。
- 新增增量/回滚内容：风险侧告警闭环字段、贷后事件/观察期字段、`store_code`、内部勾结表、贷后策略版本表、指标定义与外部成本表；信贷侧分案策略与自动触达表。
- `FirstBatchCreditAdmissionLifecycleTest`：基线 V1 → 影子差异聚合与停止 → 按产品/渠道灰度 → 全量晋级 → 回滚恢复 V1，并保留历史发布记录与差异证据。
- `CreditProductRiskConfigServiceTest`：关闭自动生效授权后新版本保持待生效，已有合同/额度不受影响；审批拒绝与回滚保留版本历史。
- `RiskStrategyReleaseServiceImplTest`：回滚创建独立发布记录，审批生效后切换指针且保留历史制品。

边界：本机未提供目标 MySQL/PostgreSQL/Oracle 实例、Nacos 发布账号或真实目标环境，以上演练使用 H2 兼容模式与内存测试夹具完成，没有执行真实目标环境数据库迁移、Nacos 灰度发布或生产回滚。真实环境演练需在具备目标库与发布窗口后按增量/回滚脚本重新执行并补充脱敏回执。

## 13.6 文档与配置

- 已更新 `docs/integration/configuration.md`：登记风控时延/外部数据/模型服务/反欺诈/名单/贷后/运营/设备/行为/催收/加验/放款复检配置项、环境变量、默认关闭与生产 Mock 拒绝要求。
- 已更新 `docs/integration/external-api-matrix.md`：新增“信贷风控增强外部能力（默认关闭）”分组，真实供应商未联通项全部标记 `UNKNOWN`，没有标记 `ACTIVE`；补充离线测试与观测关联。
- 已更新 `script/config/nacos/folypay-risk.yml`、`script/config/nacos/folypay-credit.yml`：新能力默认关闭，地址/凭证/token 仅使用 `${ENV:}` 占位且无明文密钥默认值。

## 13.7 最终命令结果

| 命令 | 结果 |
|---|---|
| `openspec validate enhance-credit-risk-control --strict` | `Change 'enhance-credit-risk-control' is valid` |
| `mvn -pl folypay-modules/folypay-risk test` | `Tests run: 496, Failures: 0, Errors: 0, Skipped: 0`，`BUILD SUCCESS` |
| `mvn -pl folypay-modules/folypay-credit test` | `Tests run: 414, Failures: 0, Errors: 0, Skipped: 0`，`BUILD SUCCESS` |
| `cd plus-ui && npx vitest run src/views/risk src/api/risk src/views/credit src/api/credit src/router --reporter=dot` | `Test Files 9 passed (9)`，`Tests 104 passed (104)` |
| `cd plus-ui && npx vue-tsc --noEmit -p tsconfig.json` | 退出码 0 |
| `cd plus-ui && npm run lint` | `oxlint src` 通过，退出码 0 |
| `cd plus-ui && npm run build` | 构建成功 |

全量 `npx vitest run` 会收集 Playwright e2e 用例，需使用独立 e2e 运行器；本记录使用与本次变更相关的 scoped Vitest 命令。

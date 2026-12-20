# Tasks

## 1. 外部接口与配置矩阵

- [x] 1.1 新建 `docs/integration/external-api-matrix.md`，按接口操作定义供应商、地区、业务能力、旧调用证据、旧配置键、迁移分类、目标服务、目标配置键、环境变量、回调、幂等、补偿、敏感数据及验收证据字段；验证矩阵包含 `ACTIVE/OPTIONAL/ARCHIVE/UNKNOWN` 判定规则且每个字段均有填写说明
- [x] 1.2 盘点旧 `sulu-folypay`、`sulu-mall`、`sulu-biz` 中 FOAL、RiskEngine、Cashier、Kynect/OCR/活体及 webhook 的真实调用与配置，逐项写入矩阵并记录代码路径；验证每个条目同时具有调用方、配置来源、协议/签名和目标归属，不复制真实地址凭证值
- [x] 1.3 盘点支付/首付/放款/还款、SMS/WhatsApp/邮件/OSS、`sulu-harvester`、`sulu-siren`/`sulu-len` 以及多国家历史渠道，结合目标墨西哥范围标记分类；验证 `fix` 任务、非目标国家和无启用证据的渠道不会被默认列为 `ACTIVE`
- [x] 1.4 为矩阵条目补齐目标 Nacos 文件、配置前缀、环境变量、回调路径、动态刷新或重启要求、新旧订单分流方式及后续业务变更；验证所有 `UNKNOWN` 项都有需要补充的环境证据，所有 `ACTIVE` 项都有部署或运维确认记录

## 2. 统一配置模板与文档

- [x] 2.1 新建 `docs/integration/configuration.md`，说明现有 Nacos 导入顺序、按服务归属的配置规则、环境变量注入、启用校验、密钥管理、原子刷新/重启和回滚流程，并链接接口矩阵；验证文档中的文件路径、配置键和环境变量与矩阵一致
- [x] 2.2 在 `script/config/nacos/application-common.yml` 增加环境化的 `integration.public-gateway-base-url` 公共基址模板，在 `folypay-gateway.yml` 只保留现有路由与实际存在的白名单；验证模板不含旧系统域名、内部地址或真实凭证，且未为未来回调提前开放匿名路径
- [x] 2.3 调整 `script/config/nacos/folypay-resource.yml` 的邮件和 SMS 敏感字段为环境变量引用，保留现有 `mail`、`sms.blends` 配置键及多供应商结构；验证现有资源服务配置语义不变，仓库差异中没有真实账号、密码或访问密钥
- [x] 2.4 为本期 Nacos 模板补充静态配置测试，覆盖公共基址、资源服务环境变量、禁止旧系统回调域名和禁止无处理方回调白名单；验证 `mvn -pl folypay-modules/folypay-resource,folypay-gateway -am test` 通过且测试能发现故意写入的明文示例

## 3. 现有功能配置门禁

- [x] 3.1 在 `folypay-mall` 新增具有业务语义的 `MallInstallmentProperties` 替代 `MallCreditService` 中默认值为 `0` 的 `@Value`，在发起分期进件前校验产品 ID 非空且大于零；验证新增单元测试覆盖未配置、零、负数和合法值，现金订单路径不受影响
- [x] 3.2 在 `script/config/nacos/folypay-mall.yml` 增加 `mall.installment.product-id` 的环境变量模板并在矩阵和配置文档登记；验证模板不再提供 `0` 默认值，配置绑定测试与 `mvn -pl folypay-modules/folypay-mall -am test` 通过
- [x] 3.3 收紧 `folypay-credit` 的 `risk.client.mode` 环境校验，保持默认 `dubbo`，允许非生产显式 `mock`，拒绝生产环境使用 Mock；验证扩展 `RiskClientModeConfigurationTest` 覆盖 dev/test/prod、未知模式和远程失败不自动降级，`mvn -pl folypay-modules/folypay-credit -am test` 通过
- [x] 3.4 增加内部服务与外部供应商配置边界测试，确认 credit 使用 `RiskService`/Dubbo 且不持有 `risk.engine.*` 外部地址凭证，mall 与 credit 继续使用既有远程契约；验证相关测试及配置扫描通过，不新增重复 HTTP 客户端配置

## 4. 出站适配与运行约束

- [x] 4.1 按矩阵在 `docs/integration/configuration.md` 为 FOAL、外部风控、KYC/OCR/活体、支付和资源通知分别记录适配归属、签名原文、超时、重试、幂等键、状态查询、异常映射及 Mock 约束；验证没有实际调用方的 FOAL 和支付项只形成契约条目，不产生空 Java 适配器
- [x] 4.2 核对并补齐 `folypay-risk` 的 `DataSourceGateway`、调用记录及外部变量提供者测试，覆盖授权失败、超时、技术失败不等于业务拒绝、请求摘要脱敏、耗时和费用记录；验证 `mvn -pl folypay-modules/folypay-risk -am test` 通过，已有能力直接复用而不是新建平行网关
- [x] 4.3 核对资源服务 SMS、邮件和 OSS 的现有远程契约及配置使用点，补齐本期环境化配置的绑定/异常脱敏测试；验证敏感字段不进入异常信息和日志，业务模块仍通过 `folypay-api-resource` 调用而非复制供应商凭证
- [x] 4.4 将每个本期实际存在调用方的出站接口与矩阵条目、配置对象、测试和指标相互关联；验证追踪号、供应商、操作、耗时、结果类别和待恢复状态可查询，未实现真实供应商的项目明确保留为后续变更且不得声明已联通

## 5. 入站回调与新旧并行基线

- [x] 5.1 在配置文档和矩阵中定义回调公网地址生成、网关路由、最小白名单、业务服务验签、事件持久化、重复/乱序处理和补偿责任；验证每个回调条目均关联实际业务处理方或明确标注后续变更，不以网关白名单代替验签
- [x] 5.2 为 FOAL、Cashier/首付、放款、还款和监控通知逐项确定独立商户/回调地址或共享入口分流方案，记录订单号、商户号、请求流水或事件版本的归属规则；验证合成用例覆盖新单、旧在贷单、重复事件、乱序事件和归属不明事件
- [x] 5.3 增加网关回调配置回归测试，确认本期没有实际处理方时不会新增匿名回调路径，已有公开商城和 health 白名单不受影响；验证 `mvn -pl folypay-gateway -am test` 通过

## 6. 离线集成验证

- [x] 6.1 执行 `mvn -pl folypay-modules/folypay-mall,folypay-modules/folypay-credit,folypay-modules/folypay-risk,folypay-modules/folypay-resource,folypay-gateway -am test`，确认本期涉及模块全部编译和测试通过，并记录实际用例数与失败项
- [x] 6.2 执行矩阵完整性和敏感信息检查，确认本期功能涉及的外部操作均可从矩阵追踪到目标配置、测试或后续变更，交付文件中无旧项目真实凭证、私钥、完整敏感报文；验证检查结果和例外审批可追踪
- [x] 6.3 执行 `openspec validate migrate-external-integrations --strict`，确认 proposal、三份 capability delta、design 和 tasks 全部有效，且变更范围仍不包含 H5、门店工作台、真实支付交易或存量数据迁移

## 7. 环境与供应商验收

- [ ] 7.1 将本期模板发布到开发/测试 Nacos 并注入环境变量，启动 mall、credit、risk、resource、gateway；验证各服务实际加载目标配置，缺失必需配置时按规格失败，日志和 actuator 不暴露敏感值
- [ ] 7.2 对矩阵中本期 `ACTIVE` 且具有目标调用方的供应商执行沙箱联通、签名、超时、状态查询和补偿验证；验证每项保存环境、时间、脱敏请求标识和结果证据，无法验证的项目保持未启用且不勾选对应验收
- [x] 7.3 对本期实际落地的回调执行公网 HTTPS、验签失败、重复/乱序通知、本地失败恢复和新旧订单分流验证；若本期没有回调实现，则验证匿名路径未开放并在验收记录中明确后续变更，不虚构供应商联通结果
- [ ] 7.4 完成生产启用检查，核对独立凭证、商户与回调分流、限额、监控告警、配置回滚和旧系统只读边界；验证只有全部必需证据通过的接口才可标记生产可用

## Workflow follow-up

- 分别创建分期 H5、门店工作台和真实支付渠道变更，并引用本变更的矩阵、配置和验收基线。
- 全部任务及项目要求的验证完成后，同步主规格并归档本变更。

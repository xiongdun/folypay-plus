# 验证记录

## 离线集成测试（任务 6.1）

执行日期：2026-12-18。

执行命令：

```bash
mvn -pl folypay-modules/folypay-mall,folypay-modules/folypay-credit,folypay-modules/folypay-risk,folypay-modules/folypay-resource,folypay-gateway -am test
```

结果：`BUILD SUCCESS`。Surefire XML 汇总如下，所有模块均为 0 失败、0 错误、0 跳过。

| 模块 | 测试数 | 失败 | 错误 | 跳过 |
|---|---:|---:|---:|---:|
| `folypay-mall` | 79 | 0 | 0 | 0 |
| `folypay-credit` | 133 | 0 | 0 | 0 |
| `folypay-risk` | 201 | 0 | 0 | 0 |
| `folypay-resource` | 4 | 0 | 0 | 0 |
| `folypay-gateway` | 2 | 0 | 0 | 0 |

覆盖的新增回归包括：

- `MallCreditServiceTest`：分期产品 ID 空、零、负数拒绝及合法值进件。
- `MallInstallmentPropertiesTest`：产品 ID 配置绑定与无默认零值。
- `RiskClientModeConfigurationTest`：dev/test/prod/production、未知模式和 Mock 隔离。
- `ExternalIntegrationBoundaryTest`：内部 Dubbo 契约与外部配置边界。
- `DataSourceGatewayTest`：授权、超时、异常、熔断、脱敏摘要、耗时和费用。
- `ResourceIntegrationConfigTest`：SMS/邮件环境变量、绑定、异常脱敏与远程契约。
- `GatewayIntegrationConfigTest`：公网基址环境化、既有白名单和无未来回调开放。

## 矩阵完整性与敏感信息检查（任务 6.2）

- 矩阵覆盖 FOAL、RiskEngine、Cashier、Kynect、YLJZ、支付/首付/放款/还款、资源通知、Harvester、Siren/Len、目标现有调用、后续变更入口、实现测试关联及新旧回调分流。
- 所有 `UNKNOWN` 项均有待补充的环境覆盖、实际开关、商户/回调归属或供应商确认要求；没有仅凭源码列入 `ACTIVE` 的旧供应商。
- 对本次 23 个变更文件的 1404 行新增内容执行旧敏感值比对，覆盖旧配置中 34 个候选敏感值，命中 0；私钥或令牌格式标记命中 0。
- 未设置敏感信息例外或豁免审批。检查命令不回显旧敏感值，结果仅记录数量和状态。

## OpenSpec 与范围校验（任务 6.3）

- `openspec validate migrate-external-integrations --strict`：通过，输出 `Change 'migrate-external-integrations' is valid`。
- proposal、三份 capability delta、design 和 tasks 均存在且有效。
- 范围复核仍为外部集成基线；不包含分期 H5、门店工作台、真实支付交易或存量数据迁移。

## 回调无实现分支检查（任务 7.3）

本期没有新增回调 Controller 或供应商回调实现。`GatewayIntegrationConfigTest` 已验证网关没有新增 callback/notify/FOAL/Cashier/integration 匿名路径，既有商城公开接口与 health 白名单保持不变；`mvn -pl folypay-gateway -am test` 为 `BUILD SUCCESS`。

FOAL、Cashier/首付、放款、还款和监控通知的实际公网 HTTPS、验签、重复/乱序、本地恢复与新旧分流验证，由后续业务变更在回调实现后执行。本记录不代表任何供应商回调已联通。

## 环境验收状态

未完成任务 7.1、7.2、7.4 需要真实 Nacos、部署环境、供应商凭证和生产检查。本文件当前只记录离线结果，不代表外部供应商已联通、回调已通过公网验证或生产已启用。环境证据通过后应在此追加环境、时间、脱敏请求标识和结果，不得用离线测试替代。

2026-12-18 再次检查：当前仅有 IDE/Maven 相关 Java 进程，没有本系统业务服务；Docker 命令不可用；`INTEGRATION_PUBLIC_GATEWAY_BASE_URL` 和 `MALL_INSTALLMENT_PRODUCT_ID` 均未注入。本次没有新增环境证据，7.1、7.2、7.4 继续保持未完成。

# 验证记录

日期：2026-12-27

## 已执行验证

| 范围 | 命令 | 结果 |
| --- | --- | --- |
| 额度调整快照 | `mvn -pl folypay-modules/folypay-credit -Dtest=RiskDecisionRequestFactoryTest,CreditLimitAdjustServiceTest test -q` | 通过 |
| 风控全量单测 | `mvn -pl folypay-modules/folypay-risk test -q` | 通过，覆盖新增初始化入口权限、参数、参数校验和委托测试及安全契约 |
| 信贷 API 契约 | `mvn -pl folypay-api/folypay-api-credit -am -DskipTests install -q` | 通过 |
| 信贷全量单测 | `mvn -pl folypay-modules/folypay-credit test -q` | 通过，覆盖归属校验、授权解析、设备/行为落库、幂等与未知设备信号保持未知 |
| 商城定向单测 | `mvn -pl folypay-modules/folypay-mall -Dtest=PurchaseCreditJourneyServiceTest,AppInstallmentJourneyServiceImplTest,MallCreditServiceTest,AppInstallmentJourneyContractTest test -q` | 通过，覆盖本人订单归属、设备/行为代理转发、空载荷校验与登录/接口契约 |
| 前端单元测试 | `cd plus-ui && npx vitest run src` | 41 个测试文件、424 个测试全部通过 |
| 前端类型检查 | `cd plus-ui && npx vue-tsc --noEmit -p tsconfig.json` | 退出码 0 |
| 前端 lint | `cd plus-ui && npm run lint` | 退出码 0 |
| OpenSpec 校验 | `openspec validate wire-credit-intake-risk-capabilities --strict` | 通过 |

## 真实验证边界

- 本次仅执行后端单元/契约测试与前端 Vitest、类型检查、lint，未在真实浏览器或真实移动设备 H5 上做端到端提交验证，也未接入厂商设备指纹 SDK。
- H5 端只采集浏览器可真实获得的安装标识、UA 系统信息、网络类型、采集来源/版本与已缓存位置；root/越狱、模拟器、篡改、Hook、代理/VPN、传感器一致性等未知字段保持缺省，不伪造结论。数据库表字段带默认值时，信贷侧写入显式空串以防默认值把未知字段变成已知的否/一致。
- 行为事件上报依赖后端 `credit.behavior.event-enabled` 开关开启且授信申请存在有效 `BEHAVIOR_EVENT` 授权；前端仅记录 `PAGE_ENTER`、`FIELD_CHANGE`、`COPY_PASTE`，不记录字段值，上报失败静默降级且不阻塞正式提交。
- 风险初始化入口需相应管理权限（反欺诈变量初始化需 `risk:variable:publish`，首批准入资产初始化需同时具备 `risk:strategy:approve` 与 `risk:model:deploy`），本次未在运行环境执行实际初始化调用。
- 商城模块全量测试 `mvn -pl folypay-modules/folypay-mall test -q` 存在既有 `StoreDeliveryOfflineFaultH2Test` 的 H2 测试上下文 Bean 歧义（`No qualifying bean of type MallOrderItemMapper: expected single matching bean but found 2: orderItemMapper,mallOrderItemMapper`），与本次改动的商城控制器/服务代码无关；本次改动涉及的商城定向测试均通过。
- 直接运行 `cd plus-ui && npx vitest run` 会收集 `e2e/*.spec.ts` 并触发 Playwright 用例误执行错误，前端单元验证以 `npx vitest run src` 为准。
- 未执行生产环境冒烟、真实风控策略命中验证或数据库迁移实跑；相关运行前置配置需在部署环境按变更说明完成。

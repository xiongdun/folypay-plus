# Tasks

## 1. 额度调整快照修复

- [x] 1.1 在额度调整决策快照写入固定离线数据版本，补充单元测试验证快照含 `offlineDataVersion` 且原有上下文校验保持
- [x] 1.2 运行 `mvn -pl folypay-modules/folypay-credit -Dtest=RiskDecisionRequestFactoryTest,CreditLimitAdjustServiceTest test` 验证通过

## 2. 风控初始化管理入口

- [x] 2.1 在变量管理接口增加受 `risk:variable:publish` 保护的幂等反欺诈变量集初始化入口及契约测试
- [x] 2.2 为首批准入编排增加请求 BO 与策略管理接口，要求 `risk:strategy:approve` 与 `risk:model:deploy` 权限并记录操作日志，补充权限、参数与幂等测试
- [x] 2.3 更新 risk 控制面安全契约测试覆盖新增端点并运行 `mvn -pl folypay-modules/folypay-risk test`

## 3. 信贷设备与行为上报契约

- [x] 3.1 扩展 `folypay-api-credit` 远程契约，增加商城客户设备与行为事件上报命令及回执对象
- [x] 3.2 在信贷侧实现归属校验、有效行为授权解析、设备保存与行为事件落库，并补充单元测试验证跨客户拒绝、开关/授权缺失拒绝与幂等
- [x] 3.3 在商城侧为旧分期与版本化授信增加客户本人设备与行为事件代理接口，补充归属校验与接口契约测试

## 4. 前端采集与上报

- [x] 4.1 新增 H5 设备基础信号采集工具与行为事件追踪工具，未知设备检测字段保持缺省，补充单元测试
- [x] 4.2 在版本化授信与分期表单接入行为采集授权勾选、设备信号随提交载荷/接口上报、行为事件批量上报与失败降级，补充页面与 API 测试
- [x] 4.3 更新三语言文案并验证现有 i18n 测试通过

## 5. 集成验证与记录

- [x] 5.1 运行后端 risk/credit 相关 Maven 测试与前端 Vitest、类型检查、lint
- [x] 5.2 记录验证命令、结果与真实验证边界到变更验证记录

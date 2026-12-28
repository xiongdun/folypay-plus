# Design

## Context

见 `proposal.md - Why`。当前风控决策要求固定离线数据版本、已发布变量集和按场景生效的策略发布。额度调整快照未写入离线数据版本；反欺诈变量与首批授信准入资产已有幂等服务，但没有管理端触发入口；H5 进件没有设备与行为信号，也没有可安全解析行为授权的商城代理。

## Goals / Non-Goals

**Goals:**
- 让 `LIMIT_ADJUST` 请求可以进入启用策略的版本解析。
- 通过已有权限体系暴露幂等初始化入口，不自动在启动时发布或替换线上策略。
- H5 只采集可真实获得的设备信息，不伪造 root/模拟器/改机等未知检测结果；行为事件仅在有效授权后上报，且上报失败不伪造成功或阻断正式提交。
- 商城代理接口校验订单归属，信贷侧校验申请归属并解析有效授权。

**Non-Goals:**
- 不新增真实设备指纹供应商 SDK 或原生桥接。
- 不自动把影子策略切换为冠军，不替代双人审批、回归和护栏。
- 不改变旧版 `/shop/installment` 下单时已触发决策的时机。
- 不改变行为采集默认关闭配置，不把行为数据明文写入日志。

## Decisions

- **额度调整快照**：在 `RiskDecisionRequestFactory.limitAdjustSnapshot` 的顶层快照写入与 `creditRequest`/`loanRequest` 相同的 `OFFLINE_DATA_VERSION`，保持离线版本固定语义一致。
- **初始化入口**：复用 `FraudVariableInitializationService` 与 `FirstBatchCreditAdmissionProvisioningService`，在风控控制面新增受保护的 `POST /provisioning/fraud-variables/initialize` 与 `POST /provisioning/credit-admission` 接口；分别要求 `risk:variable:publish` 与 `risk:strategy:approve + risk:model:deploy` 权限，写操作记录审计日志并防重。不新增启动自动执行，避免部署时隐式改变线上资产。
- **H5 设备信号**：前端只上报可从浏览器真实获得的信息：本地生成的稳定设备安装标识、UA 推导的 OS/版本、网络类型、采集来源与版本，以及本会话缓存位置。未知的环境检测字段保持缺省，不发送 `false` 伪造结论。版本化授信通过 `application.device` 随草稿/正式提交进入信贷侧；旧分期流程提交时也携带设备信息供后续关联与重评使用。
- **H5 行为事件代理**：新增商城 `device` 与 `behavior/events` 接口（版本化 `purchase-credit` 与旧 `installment` 各一组），商城只接受当前登录客户本人订单并解析授信申请号；通过 `RemoteCreditService` 传递行为批次，信贷侧校验申请归属、从已落库授权中解析有效 `BEHAVIOR_EVENT` 授权后调用既有行为事件服务。客户端不传客户身份和授权 ID。
- **前端事件采集**：记录 `PAGE_ENTER`、真实字段变更 `FIELD_CHANGE`、真实复制粘贴 `COPY_PASTE`，提交前补齐结束时间并批量上报；只有用户勾选行为采集授权并成功保存到申请后才上报。开关关闭、网络失败或授权缺失时静默跳过/降级，不影响业务提交，也不在前端显示为成功。

## Risks / Trade-offs

- [H5 设备标识不是硬件级指纹] → 明确 `captureSource=H5`，仅作为稳定安装标识；风险策略按来源区分可信度，原生 SDK 接入后可覆盖为更强标识。
- [行为事件上报增加提交延迟] → 批量单次上报、设短超时并捕获失败，不阻塞正式提交；后端默认关闭时直接返回拒绝，不产生脏数据。
- [初始化入口权限较高] → 复用现有发布/部署/审批权限并记录审计日志；首批准入仍以影子发布创建，不自动替换冠军。
- [旧分期流程决策时机较早] → 设备信息保存在申请和后续风险上下文中；真正按正式资料与行为信号决策以版本化 `/purchase-credit` 流程为准。

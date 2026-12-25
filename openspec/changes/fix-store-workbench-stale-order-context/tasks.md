# Tasks

- [x] 1.1 工作台流程编号变化时清理旧核验/订单状态，按流程或订单隔离幂等请求号，并用服务端状态恢复与校正 `verified` 和 `orderNo`；通过 Playwright 用例验证旧订单不再禁用新流程创建订单
- [x] 1.2 状态接口按订单 ID 倒序只返回当前非取消订单号；通过 H2 用例验证取消后可重新下单且状态订单号正确
- [x] 1.3 更新 OpenSpec 变更并通过 `openspec validate --strict`
- [x] 1.4 运行前端 Vitest、oxlint、vue-tsc、Playwright 与后端 `PurchaseOrderAndCollectionH2Test`

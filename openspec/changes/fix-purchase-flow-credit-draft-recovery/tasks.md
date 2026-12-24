# Tasks

## 1. 后端草稿恢复与等待态

- [x] 1.1 `PurchaseOutboxDispatcher` 增加按订单恢复授信草稿命令（到期 `PENDING`、`DEAD`、超时 `PROCESSING`），沿用原订单请求号，并让失败日志保留具体错误消息；通过 H2 用例验证首次失败后恢复、`DEAD` 重置与成功回写
- [x] 1.2 `PurchaseCreditJourneyService.state` 在订单缺少 `creditApplyNo` 时触发恢复并允许返回 `null` 等待态，命令入口继续严格校验草稿存在；通过单元测试验证恢复成功、仍不可用和跨客户拦截
- [x] 1.3 `MallInstallmentProperties.requireProductId()` 统一产品 ID 校验并在分期下单前 fail-fast；通过 H2 用例验证配置缺失时不下单不扣库存

## 2. 信贷业务快照 CURP

- [x] 2.1 `CreditCustomer.curp` 插入策略改为显式写入空值，重建 SQL 将 `credit_customer.curp` 唯一索引改为普通索引，并补充存量库迁移说明

## 3. H5 等待态

- [x] 3.1 `credit.vue` 对空授信状态按等待态处理并展示 `draftPending` 文案与刷新入口，`purchase/i18n.ts` 增加中英西文案；通过源码断言和 Playwright 用例验证无「加载失败」提示

## 4. 集成验证

- [x] 4.1 记录 OpenSpec 变更并校验 `openspec validate`
- [x] 4.2 运行后端 `folypay-mall` / `folypay-credit` 相关测试及前端 Vitest、oxlint、vue-tsc、Playwright 用例

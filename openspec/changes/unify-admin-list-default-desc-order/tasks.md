# Tasks

## 1. risk 模块默认倒序

- [x] 1.1 将风险决策、变量、变量版本、模型、模型版本、模型验证、样本、Y定义、样本标签列表的 `orderByAsc(主键)` 改为 `orderByDesc(主键)`，验证方式：`rg` 确认对应 Service 的 QueryWrapper 不再对这些主键使用 `orderByAsc`，并完成 `folypay-risk` 模块编译
- [x] 1.2 将策略、策略版本、策略发布、策略实验（`createTime desc` 后）和风险名单（`effectiveTime desc` 后）的次级主键排序改为倒序，验证方式：`rg` 确认上述 QueryWrapper 的主键排序均为 `orderByDesc`
- [x] 1.3 将无页面入口的决策特征/决策模型/决策节点/决策载荷/规则命中/风险Outbox/变量集/变量集项/变量血缘列表接口默认排序统一改为倒序，验证方式：`rg` 确认对应 Service 的 `queryPageList` 构建器均不再使用主键升序，且模块编译通过
- [x] 1.4 确认人工复审队列仍按 `dueTime asc`、预警列表仍为倒序、模型监控/公平性报告保持倒序，验证方式：`rg` 核对 `RiskReviewTaskServiceImpl`、`RiskAlertService`、模型监控相关 Mapper 排序未变

## 2. mall 模块默认倒序

- [x] 2.1 将后台门店、分类、商品、轮播图、促销活动列表默认排序改为主键倒序（分类保留父分类分组、同父分类内主键倒序），验证方式：`rg` 确认 `MallStoreServiceImpl`、`MallCategoryServiceImpl`、`MallGoodsServiceImpl`、`MallBannerServiceImpl`、`MallPromotionServiceImpl` 的查询包装器为倒序，并完成 `folypay-mall` 模块编译
- [x] 2.2 确认商城前台展示排序未受影响，验证方式：`rg` 确认 `AppStoreServiceImpl`、`AppCatalogServiceImpl`、`StoreCatalogService` 仍按 `sortOrder` 升序排序
- [x] 2.3 确认订单管理与门店员工列表保持既有倒序，验证方式：核对 `MallOrderServiceImpl` 与 `StoreEmployeeAdminServiceImpl` 的排序仍为倒序

## 3. credit 模块默认倒序

- [x] 3.1 将信贷产品列表改为按 `productId` 倒序，验证方式：`rg` 确认 `CreditProductServiceImpl` 查询包装器为 `orderByDesc(CreditProduct::getProductId)`
- [x] 3.2 为未按产品过滤的产品风险配置列表补充主键倒序，验证方式：`rg` 确认 `CreditProductRiskConfigService.list` 的无 `productId` 分支不再调用无排序的 `selectList(null)`
- [x] 3.3 将支付人工 SLA 队列改按 `paymentOrderId` 倒序、对账差异列表改按 `diffId` 倒序，验证方式：`rg` 确认 `PaymentMonitoringService` 与 `PaymentReconciliationServiceImpl` 对应查询为倒序
- [x] 3.4 确认催收工作队列默认按最早逾期日升序、还款计划/逾期按到期日升序、授信/进件/客户/额度/借据/还款申请与记录/支付订单/对账批次/加验列表保持既有倒序，验证方式：`rg` 核对相关查询排序未变

## 4. 集成验证

- [x] 4.1 编译或测试 risk、mall、credit 三个模块验证全部改动可构建，验证方式：执行 Maven 模块编译/测试命令并确认无失败
- [x] 4.2 审查完整 diff 确认仅改动上述后端排序子句、未修改前端与商城前台排序逻辑，验证方式：`git diff --stat` 与 `git diff` 核对受影响文件范围

## Workflow follow-up

- 按项目流程评审通过后归档本变更。

# Tasks

## 1. 商城门店状态

- [x] 1.1 在 `plus-ui/src/shop/store/shop.ts` 新增 `selectedStore`、`setSelectedStore` 与派生 `currentStoreId`（优先级：已选门店 → 账号常用门店 → 最近门店），并导出入口类型解析辅助 `plus-ui/src/shop/purchase/entry.ts`；通过新增单测验证优先级与入口参数校验
- [x] 1.2 在个人中心修改常用门店时清空不再一致的 `selectedStore`，退出登录时清空 `selectedStore` 与 `defaultStoreId`；通过单测或源码断言验证清理逻辑

## 2. 门店页选择目标门店

- [x] 2.1 在 `plus-ui/src/shop/views/stores.vue` 的最近门店卡片和全部门店卡片增加“设为目标门店”操作与已选标识，定位成功后不再自动把最近门店设为已选；通过 SFC 编译测试与源码断言验证
- [x] 2.2 门店页选择后写入 `selectedStore`，已登录时同步 `defaultStoreId` 并调用 `saveMyPreference`，存在安全 `redirect` 时携带 `entry` 返回原商品页；补充中/英/西三语文案并通过文案覆盖测试

## 3. 到店入口续接

- [x] 3.1 `goods.vue` 改用 `shop.currentStoreId`；未登录跳登录时携带 `redirect` 与 `entry`，无门店跳门店页时携带 `redirect` 与 `entry`，挂载时消费合法 `entry`（有库存时）并在触发前清除 URL 参数；通过源码断言与路由参数测试验证
- [x] 3.2 `login.vue` 登录成功后保留合法 `entry` 回跳原商品页；验证登录回跳逻辑与安全重定向规则一致
- [x] 3.3 `checkout.vue` 与首页门店展示统一使用 `selectedStore`/`currentStoreId` 派生值；通过源码断言验证

## 4. 集成验证

- [x] 4.1 运行商城相关 Vitest 用例、SFC 编译检查与前端 lint，确认全部通过且无新增告警

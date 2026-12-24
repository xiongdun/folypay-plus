# Design

## Context

商城前端位于 `plus-ui/src/shop`。定位得到的最近门店保存在 Pinia 的 `nearestStore`，账号常用门店保存在 `defaultStoreId`（登录时由 `getMyPreference()` 回填，个人中心修改并 `saveMyPreference`）。商品页用两者推断到店入口的目标门店；门店页只展示门店列表，不写回任何状态。登录回跳使用 `safeShopRedirect`，会丢弃 query 参数。

## Goals / Non-Goals

**Goals:**

- 门店页可显式选择目标门店，并让选择在商品页、门店页、下单页一致生效。
- 从商品页被引导到门店页、以及未登录先登录的场景，选完门店后自动续接原入口。
- 已登录客户的选择同步到账号常用门店。

**Non-Goals:**

- 不新增门店页上的“预约到店/到店购买”入口（门店页没有意向商品上下文）。
- 不修改后端接口与数据模型。
- 不改变定位门店展示、城市/邮编筛选和门店列表排序。

## Decisions

1. **新增独立的 `selectedStore` 状态与派生的 `currentStoreId`**
   - `selectedStore` 只由客户在门店页点击选择写入；`currentStoreId = selectedStore?.storeId ?? defaultStoreId ?? nearestStore?.storeId`。
   - 商品页和下单页统一读取 `currentStoreId`，不再各自拼优先级（原商品页用 `defaultStoreId ?? nearestStore`，下单页用 `nearestStore ?? defaultStoreId`，不一致）。
   - 门店页不再在定位成功后把最近门店写入选中状态，只保留 `nearestStore` 作为兜底；当前已选标识按 `currentStoreId` 判断，已登录客户带账号常用门店进入门店页时也能看到已选标记。
   - 备选方案是复用 `nearestStore` 存客户选择，但会混淆“定位结果”和“客户选择”，且重新定位会覆盖客户选择，故不采用。

2. **入口续接用路由 query 传递 `entry`，登录回跳单独携带**
   - 商品页跳门店页时传 `redirect`（原商品页 path）和 `entry`（`APPOINTMENT_VISIT` / `BUY_IN_STORE`）；门店页选定后校验安全站内路径并 `router.replace` 回商品页，回跳仍带 `entry`。
   - 商品页挂载并加载商品后若发现合法 `entry` 且商品有货，先清除 URL 中的 `entry` 再自动调用原入口，避免刷新重复触发建单。
   - 未登录点击入口时跳登录页，query 同时带 `redirect` 和 `entry`；登录成功后按 `safeShopRedirect` 清理后附加 `entry` 回商品页。`safeShopRedirect` 保持剥离 query 的安全语义不变。
   - 备选方案是放在 Pinia 内存里，但用户中途离开再回到同一商品页会误自动建单，路由 query 在消费后立即清除更可控。

3. **选择即同步账号偏好**
   - 已登录客户在门店页选择时先更新本地 `selectedStore` 和 `defaultStoreId`，再调用现有 `saveMyPreference({ defaultStoreId })`；保存失败不阻断本地选择和续接。
   - 个人中心修改常用门店时若与新值不同则清空 `selectedStore`，退出登录时清空 `selectedStore` 与 `defaultStoreId`，避免旧选择覆盖新设置或跨账号残留。

## Risks / Trade-offs

- [刷新后 `selectedStore` 丢失（定位失败且未登录）] → 门店页和商品页仍可用；已登录客户选择已写入账号常用门店，重新登录后由偏好回填。
- [`entry` 续接在商品下架/无库存时触发] → 仅当商品有库存时自动续接，否则停留在商品页。
- [偏好保存请求失败] → 仅影响下一设备默认值，本地选择与续接不受影响。

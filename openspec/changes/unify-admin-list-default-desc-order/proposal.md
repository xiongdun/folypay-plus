# Proposal

## Why

风险、商城、信贷模块新增的后台列表页默认按主键升序或 `sortOrder` 升序返回，新产生的数据排在后面，与后台按最新记录优先查看的使用习惯不一致（如风险决策列表按决策ID升序展示）。需要将这批后台列表的默认排序统一改为倒序。

## What Changes

- 后端 risk、mall、credit 模块的后台分页/列表查询，在未显式指定排序时默认按主键倒序（最新记录在前）；已有 `createTime desc` 的列表将主键兜底也改为倒序。
- mall 后台管理列表（门店、分类、商品、轮播图、促销）默认改为按主键倒序，不再以后台列表的 `sortOrder` 作为默认排序；商城前台展示仍按原 `sortOrder` 逻辑，不受影响。
- credit 产品、产品风险配置（无产品过滤时）、支付人工 SLA 队列、对账差异列表补上或改为倒序。
- 保留业务优先级队列和详情子列表的既有顺序：人工复审按到期时间升序、催收队列默认按最早逾期日升序、还款计划按到期日升序，以及详情页时间线/期次等明细按业务时间正序。
- 仅调整后端默认排序，不改前端代码、不改接口结构、不改数据库表结构。

## Capabilities

### New Capabilities

- `admin/list-ordering`: 后台业务列表默认排序行为，包括跨 risk/mall/credit 模块的默认倒序规则、商城后台列表与前台展示排序解耦、业务队列与详情子列表的排序例外。

### Modified Capabilities

无。

## Impact

- 影响代码：`folypay-modules/folypay-risk`、`folypay-modules/folypay-mall`、`folypay-modules/folypay-credit` 中后台列表查询的 QueryWrapper 排序子句。
- 影响接口：上述模块的管理端列表接口默认返回顺序；请求参数与返回结构不变。
- 不受影响：前端页面请求、商城前台商品/门店展示排序、数据库结构、内部匹配/任务调度使用的排序。

# Design

## Context

后台 risk、mall、credit 列表均通过 MyBatis-Plus 的 `QueryBuilder.lambda(...)` 或 `LambdaQueryWrapper` 构造查询，前端默认只传分页与筛选条件、不传排序字段（催收工作队列的 `sortField` 例外）。因此页面显示顺序完全由后端 QueryWrapper 的 `orderByAsc`/`orderByDesc` 或数据库默认顺序决定。当前多个新增列表显式写死主键升序，商城管理列表使用 `sortOrder asc`，导致新记录落在后面。参见 proposal.md。

## Goals / Non-Goals

**Goals:**

- 后台记录型列表默认按主键倒序返回，最新记录在前。
- 已有 `createTime desc` 的列表使用主键倒序作为次级排序，避免同秒记录升序排列。
- 明确保留业务队列、明细时间线及商城前台展示排序的原有顺序。
- 仅修改后端查询排序，不改变接口契约、前端请求与数据库结构。

**Non-Goals:**

- 不新增前端排序交互或列排序控件。
- 不改变商城前台（App）商品、门店、分类的展示排序。
- 不调整数据库索引、表结构或分页参数协议。
- 不改变详情页内部业务明细（期次、时间线、尝试记录等）的既有顺序。

## Decisions

1. **记录型列表统一按主键倒序**
   - 对显式 `orderByAsc(主键)` 的列表改为 `orderByDesc(主键)`，包括风险决策、变量、模型、样本、Y定义、样本标签、信贷产品、支付人工SLA队列、对账差异。
   - 理由：现有主键按生成顺序递增，主键倒序即最新记录在前；无需额外依赖 `createTime` 存在性，且与分页组合稳定。
   - 备选：按 `createTime desc` 排序；但部分表创建时间可能相同或为空，需再加主键排序，收益不高于直接主键倒序。

2. **创建时间倒序列表的主键兜底改为倒序**
   - 策略、策略版本、策略发布、策略实验、风险名单保留 `createTime/effectiveTime desc` 主排序，将次级主键排序由 `asc` 改为 `desc`。
   - 理由：保持“按时间最新优先”的语义，同时让同一时间写入的记录也满足最新在前。

3. **商城后台列表移除 `sortOrder` 默认排序**
   - 门店、分类、商品、轮播图、促销活动后台列表改为按主键倒序；分类保留父分类分组、同一父分类内主键倒序，配合前端 `handleTree` 构建树。
   - 商城前台查询（`AppStoreServiceImpl`、`AppCatalogServiceImpl`、`StoreCatalogService`）继续按 `sortOrder asc` 展示，不受后台排序调整影响。

4. **业务队列与详情子列表保持原顺序**
   - 人工复审队列按 `dueTime asc`，催收工作队列默认按 `earliest_due_date asc`，还款计划/逾期列表按 `dueDate asc`，详情时间线与期次明细保持正序。
   - 这些顺序表达业务优先级或自然时间线，不属于“新增记录列表”，不纳入倒序改造。

5. **不新增公共排序工具**
   - 直接在各 Service 的 QueryWrapper 上调整 `orderByDesc`/`orderByAsc`，沿用现有 `QueryBuilder` 能力，不引入封装层。

## Risks / Trade-offs

- [分页稳定性] 仅按非唯一字段排序时分页可能出现重复/漏行 → 所有倒序查询均以主键或主键兜底排序。
- [后台操作习惯变化] 商城管理列表不再按配置的 `sortOrder` 展示 → 管理员仍可在编辑表单中维护 `sortOrder`，前台展示不变；如需按显示顺序查看，后续可单独增加排序控件。
- [测试断言] 现有或新增单元测试可能断言默认顺序 → 实施后运行相关模块测试与编译验证，必要时更新断言。

## Migration Plan

- 无数据库迁移、无配置变更；直接发布 risk、mall、credit 模块即可生效。
- 回滚：还原各 Service 查询包装器的排序子句即可，无数据副作用。

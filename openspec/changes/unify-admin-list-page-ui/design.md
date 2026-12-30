# Design

## Context

参考页为 `plus-ui/src/views/mall/goods/index.vue`。项目已经具备列表页所需的公共能力：`useSearchToggle`、`useTableSelection`、`RightToolbar`，以及 `_search-panel.scss`、`_table-toolbar.scss`、`_query-form.scss` 中的页面壳、折叠筛选、工具栏和图标按钮样式。Element Plus 2.14.7 的 `fixed="right"` 固定列使用 sticky 定位并自带横向滚动阴影，现有 `_table.scss` 已处理固定列与深色模式背景。参见 proposal.md 了解改造动机。

## Goals / Non-Goals

**Goals:**

- 以现有参考页和 hooks/样式为基准统一 mall、credit、risk 列表页，不新增平行组件或工具函数。
- 保留各页面既有的业务按钮、权限标识、接口请求、弹窗和表单状态逻辑。
- 在详情页和分析页只做操作列与刷新图标的局部统一。

**Non-Goals:**

- 不修改后端接口、权限点、路由、菜单或数据模型。
- 不新增后端不支持的批量修改/删除能力。
- 不修改 mall、credit、risk 之外的后台页面或商城前台页面。
- 不重构详情页、分析页的整体信息架构和多卡片布局。

## Decisions

1. **直接复用现有 hooks 与样式，不新增包装组件**
   - 列表页直接使用 `useSearchToggle()` 管理 `showSearch`，使用 `.search-wrap > .search-panel` 和 `.panel-heading.search-panel-toggle` 实现折叠标题。
   - 需要批量/工具栏操作的页面使用 `useTableSelection(getRowId)` 与在表格首列添加 `type="selection"`，按钮绑定 `single` / `multiple`。
   - 表格统一补充 `class="data-table"`，复用以 `_search-panel.scss` 中 `.data-table .el-button.is-link` 为基础的方形图标按钮样式。
   - 原因：项目已有成熟实现，避免创建无业务语义的包装组件；不修改全局 `/assets/styles` 也能把影响限制在目标页面。

2. **操作列固定右侧并仅使用图标**
   - 所有目标范围内的操作列统一使用 `fixed="right"`，保留 `label="操作"` 作为列头。
   - 文字按钮改为 `el-tooltip` 包裹的 `link` 图标 `el-button`，tooltip 内容沿用原操作文案；保留 `v-hasPermi`、`v-if`、`:loading` 和 `type`（primary/success/warning/danger）。
   - 根据原按钮文案选择 Element Plus 图标：查看/详情用 `View`，编辑用 `Edit`，新增/新版本用 `Plus`，删除/作废用 `Delete`，审批/通过用 `CircleCheck`，驳回/拒绝/取消用 `CircleClose` 或 `Close`，上架/发布用 `Upload`，下架用 `Download`，刷新用 `Refresh`，其余按语义选用已注册图标。
   - 通过 `fixed="right"` + 现有 `_table.scss` 实现悬浮固定效果，不新增全局表格 CSS，避免影响其他模块。

3. **刷新入口统一为圆形图标**
   - 表格工具栏优先使用 `<right-toolbar v-model:show-search="showSearch" :search="false" @query-table="...">`，沿用其圆形 `Refresh` 图标和 tooltip。
   - 没有工具表格或卡片级刷新（如支付监控、人工队列、独立卡片）使用 `el-tooltip content="刷新..."` + `<el-button circle icon="Refresh" :loading="loading" />`。
   - 行内业务刷新动作（如刷新支付指令）保留点击逻辑，仅将按钮改为图标 + tooltip。
   - 原搜索卡片头部或工具栏中的文字刷新按钮移除，避免重复刷新入口。

4. **页面分类与改造边界**
   - 列表页：具备查询区和主表格的页面完整统一筛选折叠、工具栏/勾选、图标刷新和固定图标操作列。
   - 风险 `operations`、信贷 `audit` 作为分析页，仅统一刷新图标，不重构多卡片布局。
   - 信贷各 `detail.vue` 与风险 `decision/detail.vue` 作为详情页，仅统一其中操作列和刷新图标。
   - 分类树页无查询条件不新增空筛选区；无批量/工具栏操作的只读列表不增加无用途勾选列。

5. **保留业务实现**
   - 不改变列表请求、分页、日期范围、查询参数、权限标识和弹窗提交流程。
   - 页面内重复的 `.toolbar-shell` 局部样式在改造时删除，改为复用全局 `_table-toolbar.scss`。

## Risks / Trade-offs

- **操作较多的列（如风险复核 8 个操作、策略版本 7 个操作）使用图标按钮后仍可能较宽** → 使用紧凑图标按钮，保留 tooltip 原文字，列宽按图标数量收窄，仍保持右侧固定。
- **部分页面有多个独立查询卡片或子表** → 列表页只以主列表为完整改造对象，辅助卡片/子表统一操作列与刷新图标，避免过度重构。
- **图标语义可能不够直观** → 所有图标按钮必须提供 tooltip，危险操作保留 `type="danger"`。
- **改动面广** → 按模块分批修改并运行 lint、类型检查和构建，逐模块检查 `fixed="right"`、`right-toolbar` 与文字刷新残留。

## Migration Plan

1. 先完成 OpenSpec 方案与任务清单。
2. 按 mall、credit、risk 顺序逐模块改造，详情/分析页最后做局部统一。
3. 使用 `rg` 核查 scope 外无改动、无文字刷新按钮残留、操作列均已固定并使用图标。
4. 在 `plus-ui` 运行 lint、类型检查与生产构建，修复发现的问题后回填任务并做变更校验。

## Open Questions

无。

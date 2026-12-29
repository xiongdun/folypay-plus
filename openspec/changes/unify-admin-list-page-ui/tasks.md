# Tasks

## 1. mall 模块列表页统一

- [x] 1.1 为 goods、banner、promotion、store 列表的操作列补充 `fixed="right"` 并核对现有图标按钮与 tooltip 完整，验证方式：`rg` 检查四个页面的操作列均含 `fixed="right"` 且页面无文字操作按钮
- [x] 1.2 将 order 列表操作列中的详情、完成、交付、对账、取消等文字按钮改为图标 + tooltip，保留 `fixed="right"`、权限和条件显示，验证方式：检查 `order/index.vue` 操作按钮仅含图标且 tooltip 保留原业务文案
- [x] 1.3 为 category 树表工具栏补充 `right-toolbar` 刷新图标，并为操作列添加 `fixed="right"`，验证方式：检查 `category/index.vue` 工具栏存在圆形刷新入口且操作列固定右侧
- [x] 1.4 将 store-employee 页面重构为统一列表骨架：可折叠筛选卡片、统一工具栏与圆形刷新图标、`data-table`、固定右侧图标操作列，验证方式：检查 `store-employee/index.vue` 使用 `useSearchToggle`、`search-panel-toggle`、`right-toolbar` 和图标操作按钮

## 2. credit 模块列表页统一

- [x] 2.1 为 customer、grant、intake、line、loan、collection、product、repayment 列表页的筛选卡片增加可折叠标题与 `useSearchToggle`，表单统一 `query-form` 与带图标搜索/重置按钮，验证方式：检查各页面存在 `search-wrap`、`is-collapsed`、`search-panel-toggle` 和 `useSearchToggle`
- [x] 2.2 为 payment、product-risk、verification 的查询条件增加或迁移到可折叠筛选卡片，验证方式：检查三个页面查询条件位于 `search-panel` 且可通过标题切换折叠
- [x] 2.3 统一 credit 列表页工具栏结构、标题和圆形刷新图标，移除文字“刷新/刷新监控/刷新队列”按钮，表格补充 `data-table`，验证方式：`rg` 检查 `views/credit` 列表页无纯文字刷新按钮且表格工具栏使用 `right-toolbar` 或同风格圆形图标按钮
- [x] 2.4 将 credit 全部列表页操作列统一为 `fixed="right"` 的图标 + tooltip 按钮（补齐 repayment 待核销表未固定的操作列），保留权限、loading 与危险颜色，验证方式：检查 `views/credit/*/index.vue` 操作列均固定右侧且操作按钮不显示文字
- [x] 2.5 对 credit 详情页（collection/customer/grant/intake/line/loan `detail.vue`）仅统一操作列和刷新图标，保持详情布局不变，验证方式：检查详情页操作列使用固定右侧图标按钮、刷新入口使用图标，未改动其他布局结构
- [x] 2.6 将 credit/audit 分析页的“回查刷新”等刷新操作改为图标按钮，保持页面结构不变，验证方式：检查 `credit/audit/index.vue` 不再存在文字刷新按钮

## 3. risk 模块列表页统一

- [x] 3.1 将 alert、decision、list、model、review、strategy、variable 列表页及页面内子表的操作列按钮改为图标 + tooltip，统一 `fixed="right"` 并按图标数量收窄列宽，验证方式：检查对应页面的操作列按钮均为图标按钮且带 tooltip、权限与条件显示保留
- [x] 3.2 为 blacklist、fraud、insider、model-monitor、sample-label 补齐统一骨架：筛选区折叠、工具栏/标题、圆形刷新图标、表格 `data-table` 和固定右侧图标操作列，验证方式：检查上述页面使用 `search-panel-toggle`、`right-toolbar` 或圆形刷新图标，操作列固定且仅图标
- [x] 3.3 对 risk/operations 分析页与 risk/decision/detail 详情页仅统一刷新图标和已有操作列，保持整体结构不变，验证方式：检查 `operations/index.vue` 无文字刷新按钮、`decision/detail.vue` 操作列固定且使用图标

## 4. 集成验证

- [x] 4.1 检查目标模块操作列固定与图标化、刷新图标化无遗漏，验证方式：使用 `rg` 扫描 `plus-ui/src/views/mall`、`credit`、`risk` 中 `label="操作"` 所在列均含 `fixed="right"`，且不存在纯文字刷新按钮
- [x] 4.2 检查改动范围仅包含目标模块页面和本 OpenSpec 变更，验证方式：执行 `git status --short` 核对其余模块文件未修改
- [x] 4.3 在 `plus-ui` 执行 lint、类型检查和生产构建并修复错误，验证方式：运行 `pnpm lint`、`pnpm exec vue-tsc --noEmit`、`pnpm build` 均通过
- [x] 4.4 回填任务并校验 OpenSpec 方案，验证方式：执行 `openspec validate unify-admin-list-page-ui --strict` 通过且任务进度全部完成

## Workflow follow-up

- 按项目流程评审通过后归档本变更。

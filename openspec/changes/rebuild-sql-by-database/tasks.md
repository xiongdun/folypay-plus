# Tasks

## 1. 结构盘点与合并规则

- [x] 1.1 建立最终结构合并清单：以当前 MySQL 基线、有效增量、Java 实体/Mapper 交叉核对每个物理库的最终表、列、类型、默认值、索引、约束、函数、触发器和序列；为 69 个存量 SQL（含 `update`）逐一标记“合并入重建脚本 / 仅存量升级 / 仅回滚 / 历史材料”。验证：清单覆盖全部存量文件且无未分类文件，已基线包含的重复字段（如 status-audit）和升级专用 `update_6.0.0-6.1.0.sql` 有明确结论。
- [x] 1.2 固定跨库与共享对象归属：将 payment-channel 的 credit 支付表、`repay_apply.period_no` 归 credit，`mall_order` 首付字段和索引归 mall；将 cloud/job/AI/workflow 及功能菜单字典归 system，并去重 `undo_log`、Oracle 序列/索引。验证：清单中每个受管对象只属于一个目标库，静态扫描新脚本无跨业务库引用。
- [x] 1.3 清理初始化数据冲突：扫描 `sys_menu`、`sys_dict_type`、`sys_dict_data`、`sys_client` 的主键/唯一键冲突，重新分配 `1762700000000000009` 等冲突 ID，保留所有原种子项并按父菜单、字典类型、字典数据等依赖排序。验证：对合并后的种子键做唯一性检查无重复，业务字典类型与数据引用均可对应。
- [x] 1.4 定义业务库测试数据契约：为 credit、mall、risk 最终清单中的每张表设计恰好 10 条可识别记录，明确测试 ID 号段、主键/业务键、跨表关联顺序、唯一键取值、状态与金额一致性，以及账号/凭证类行的停用或不可验证值；验证：最终清单每张业务表都有 10 个逻辑键，system 表不在测试数据集内，三种方言共用同一契约。

## 2. MySQL 8.4 重建脚本

- [x] 2.1 创建 `script/sql/mysql/8.4/01_polypay_plus_system.sql`：合并 cloud、job、AI、workflow 的最终表及非表对象，去重 `undo_log`，写入平台基础数据与信贷、商城、风控的 system 菜单/字典/客户端数据；采用存在则删除再创建。验证：在 MySQL 8.4.9 专用库空库及已有数据状态各执行一次、再连续执行一次均成功，表/对象无重复，system 种子清单与 1.3 一致。
- [x] 2.2 创建 `script/sql/mysql/8.4/02_polypay_plus_credit.sql`：合并信贷基线、分期、取消、补件、风控集成、身份核验、管理运营、支付（credit 部分）等最终结构和本库必要初始化数据，并按 1.4 为每张最终业务表额外写入 10 条测试记录。验证：MySQL 8.4.9 上执行及重复执行成功，最终清单包含所有有效增量列/表/索引且无重复列，每表正式数据之外恰有 10 条可识别测试记录且关联有效。
- [x] 2.3 创建 `script/sql/mysql/8.4/03_polypay_plus_mall.sql`：合并商城基线、分期、取消/恢复、FOAL、门店工作台及 payment-channel 的 mall 部分最终结构，并按 1.4 为每张最终业务表额外写入 10 条测试记录。验证：MySQL 8.4.9 上执行及重复执行成功，`mall_order` 同时具备分期、支付、交付、门店与取消相关最终字段和索引，每表正式数据之外恰有 10 条可识别测试记录且关联有效。
- [x] 2.4 创建 `script/sql/mysql/8.4/04_polypay_plus_risk.sql`：合并风控基线及有效增量，写入本库必要的初始化数据，并按 1.4 为每张最终业务表额外写入 10 条测试记录。验证：MySQL 8.4.9 上执行及重复执行成功，最终表/索引/种子清单完整，每表正式数据之外恰有 10 条可识别测试记录且关联有效，脚本不写 `sys_*` 表。

## 3. PostgreSQL 13.6 / 14.2 重建脚本

- [x] 3.1 先建立 MySQL→PostgreSQL 类型/默认值/注释/触发器转换表并创建 `script/sql/postgresql/13.6-14.2/01_polypay_plus_system.sql`：补齐 AI 函数/触发器、workflow 等缺失或差异对象，合并 system 初始化数据并处理 `undo_log` 序列。验证：PostgreSQL 13.6 与 14.2 两个空库分别执行并重复执行均成功，函数/触发器存在且无重复，表与种子清单和 MySQL system 等价。
- [x] 3.2 创建 `script/sql/postgresql/13.6-14.2/02_polypay_plus_credit.sql`：按 MySQL 最终信贷结构补齐缺项，包含 installment、loan-request、payment-channel 的 credit 部分、identity、admin 等，并按 1.4 写入每表 10 条逻辑一致的测试记录。验证：分别在 PostgreSQL 13.6 和 14.2 执行及重复执行成功，列/约束/索引与 MySQL credit 逐项等价，每表正式数据之外恰有 10 条与 MySQL 逻辑键一致的测试记录，脚本不操作 mall 库。
- [x] 3.3 新增 PostgreSQL mall 基线并创建 `script/sql/postgresql/13.6-14.2/03_polypay_plus_mall.sql`：补齐 MySQL mall 全部最终表、字段、索引和约束，合并 payment-channel 的 mall 部分，并按 1.4 写入每表 10 条逻辑一致的测试记录。验证：在 PostgreSQL 13.6 和 14.2 执行及重复执行成功，表/关键列与 MySQL mall 等价，原仅 MySQL 的分期/恢复字段不缺失，每表正式数据之外恰有 10 条与 MySQL 逻辑键一致的测试记录。
- [x] 3.4 创建 `script/sql/postgresql/13.6-14.2/04_polypay_plus_risk.sql`：核对并合并风控当前最终结构和本库初始化数据，并按 1.4 写入每表 10 条测试记录。验证：在 PostgreSQL 13.6 和 14.2 执行及重复执行成功，表/列/索引与 MySQL risk 等价且无命名冲突，每表正式数据之外恰有 10 条与 MySQL 逻辑键一致的测试记录。

## 4. Oracle 12c 重建脚本

- [x] 4.1 建立 MySQL→Oracle 类型/默认值/注释/序列/触发器转换表并创建 `script/sql/oracle/12c/01_polypay_plus_system.sql`：合并 cloud、job、AI、workflow 的最终结构，补齐 AI 缺失对象，去重 `undo_log` 的序列、触发器和索引，写入 system 初始化数据。验证：Oracle 12c R2+ 目标脚本在经用户确认的兼容替代运行时 Oracle XE 21c 上空库、脏数据及重复执行成功，序列/触发器等对象各存在一份，规范化结构对比与 MySQL system 等价；实际 Oracle 12.2 上线前按 README 做同脚本冒烟。
- [x] 4.2 创建 `script/sql/oracle/12c/02_polypay_plus_credit.sql`：按 MySQL 最终结构补齐 Oracle 信贷所有最终表、字段、约束、索引和本库必要初始化数据，并按 1.4 写入每表 10 条逻辑一致的测试记录。验证：Oracle XE 21c（经确认的 12c R2+ 兼容验证运行时）空库、脏数据及重复执行成功，逐表/逐列清单与 MySQL credit 等价，每表正式数据之外恰有 10 条与 MySQL 逻辑键一致的测试记录，脚本不操作其他库。
- [x] 4.3 创建 `script/sql/oracle/12c/03_polypay_plus_mall.sql`：按 MySQL 最终结构创建 Oracle mall 全量表、字段、约束、索引及本库必要初始化数据，并按 1.4 写入每表 10 条逻辑一致的测试记录。验证：Oracle XE 21c（经确认的 12c R2+ 兼容验证运行时）空库、脏数据及重复执行成功，逐表/逐列清单与 MySQL mall 等价，每表正式数据之外恰有 10 条与 MySQL 逻辑键一致的测试记录。
- [x] 4.4 创建 `script/sql/oracle/12c/04_polypay_plus_risk.sql`：按 MySQL 最终结构创建 Oracle risk 全量表、字段、约束、索引及本库必要初始化数据，并按 1.4 写入每表 10 条逻辑一致的测试记录。验证：Oracle XE 21c（经确认的 12c R2+ 兼容验证运行时）空库、脏数据及重复执行成功，逐表/逐列清单与 MySQL risk 等价，每表正式数据之外恰有 10 条与 MySQL 逻辑键一致的测试记录。

## 5. 跨方言一致性与应用兼容性

- [x] 5.1 从四个实际数据库运行时导出规范化结构清单并对比：MySQL 8.4.9、PostgreSQL 14.2/13.6 及经用户确认的 Oracle 兼容验证运行时 XE 21c；逐库比较表集合、列名、类型、可空性、主键/唯一键/索引、ON UPDATE 触发器/序列数量、正式种子行数、业务库每表测试记录数及逻辑测试键，验证唯一键、引用、状态一致性，确认 system 无测试记录，修正任何非方言差异。验证：对比报告仅保留类型系统和排序规则方言差异，无缺失业务表/关键列/索引；每个业务表在正式数据之外恰有 10 条跨方言逻辑键一致的测试记录，system 测试记录为 0。
- [x] 5.2 使用重建后的 MySQL 四库对 system、credit、mall、risk 做最小启动与关键查询冒烟，确认实体、Mapper 和初始化菜单/字典可用。验证：服务启动成功且商品、信贷、风控各执行一条代表性查询/初始化数据读取成功。
- [x] 5.3 执行全矩阵验证：MySQL 8.4.9、PostgreSQL 14.2、PostgreSQL 13.6、Oracle XE 21c（经确认的 Oracle 兼容验证运行时）各自四库/Schema，使用全新库执行、写入脏数据后重建、再重复执行两轮；验证：全部脚本退出码为 0，清理后无旧数据，重复执行后的结构与种子清单一致。

## 6. 执行入口文档与历史归档

- [x] 6.1 编写 `script/sql/README.md`：列明方言/版本/物理库与逻辑库映射、数据库创建前置条件、`01`–`04` 推荐顺序、执行方式、破坏性警告、PostgreSQL 双版本与 Oracle 12c 注意事项、来源映射和验证结论，并说明 credit/mall/risk 每表额外 10 条测试记录的标识、范围、关联原则及敏感记录不可登录，system 不含测试记录。验证：照 README 从空环境可确定唯一入口、顺序与测试数据边界，不依赖 `legacy`。
- [x] 6.2 将原基线、增量、update 与 rollback 全部移入 `script/sql/legacy/`，保留原相对结构并在 README 标注仅历史参考；更新仓库中仍指引旧 SQL 为当前初始化入口的文档。验证：新目录只保留三种方言重建入口、README 和 legacy，旧脚本无遗漏、现有引用无失效。

## Workflow follow-up

- 按验证结果评审后，再同步并归档本 OpenSpec 变更；归档前不得把实现任务标记为完成。

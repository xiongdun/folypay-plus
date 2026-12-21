# Design

## Context

当前 `script/sql` 有 69 个文件：MySQL 37 个加 1 个 `update`，PostgreSQL 28 个，Oracle 3 个。运行配置中的物理库是 `polypay_plus_system`、`polypay_plus_credit`、`polypay_plus_mall`、`polypay_plus_risk`，其中 system 被 system/gen/resource/job/ai/workflow/snail-job/snail-ai 共用，而 SQL 注释仍使用 `ry-cloud`、`ry-credit` 等逻辑名。

盘点确认了以下必须处理的事实：

- `ry-credit-payment-channel.sql` 和 PostgreSQL 对应脚本同时修改 credit 与 mall 的结构，不能归入单一数据库入口。
- `ry-mall-menu.sql`、`ry-credit-dict.sql`、`ry-credit-admin-menu.sql`、`ry-risk-menu.sql`、`ry-mall-installment-menu.sql` 的目标都是 system 库。
- 部分增量已被基线吸收，例如 `ry-credit-status-audit.sql` 的字段已在 `ry-credit.sql` 中出现；`update/update_6.0.0-6.1.0.sql` 只适用于 6.0.0 存量库升级。
- `ry-cloud.sql` 与 `ry-workflow.sql` 都定义 `undo_log`；Oracle 两份基线还重复定义 `UNDO_LOG_SEQ` 与 `ix_log_created`。
- 种子数据存在真实主键冲突：`sys_dict_data` 的 `1762700000000000009` 同时被 `ry-mall-menu.sql`（`mall_banner_target_type / NONE`）和 `ry-mall-installment-menu.sql`（`mall_pay_type / INSTALLMENT`）占用；合并 system 种子前必须解决。
- MySQL 结构最完整；PostgreSQL 缺 mall 基线及多项信贷/商城增量，Oracle 只有 cloud/job/workflow 三份基线。
- 已确认业务库每张最终业务表需要额外 10 条测试记录；当前 MySQL 最终模型对应 credit 48 张、mall 26 张、risk 34 张，共 108 张业务表、每种方言 1080 条测试记录，system 不写测试记录。

需求见 `specs/database/initialization/spec.md`；本设计只说明实现方式。

## Goals / Non-Goals

**Goals:**

- 三种方言、四个物理库各有一份可直接执行的最终全量重建脚本。
- 所有有效结构可追溯到现有基线或增量，并补齐 PostgreSQL、Oracle 的缺失对象。
- 脚本可重复执行，执行后得到确定的结构与初始化数据。
- credit、mall、risk 每个业务库每表固定获得 10 条跨方言一致、关联有效的测试记录。

**Non-Goals:**

- 不保留任意环境的历史业务数据，不提供增量升级或降级路径。
- 不修改业务 API、Java 领域逻辑、数据库连接配置或 Nacos 配置。
- 不依赖服务启动时自动执行 SQL，不创建数据库账号或授权。
- 不把未知的第三方对象纳入清理范围；脚本只管理清单内对象。
- 不向 system 库添加测试记录，不生成可直接登录的测试账号或真实凭证。

## Decisions

### D1：方言、版本与物理库目录

```text
script/sql/
  README.md
  mysql/8.4/
    01_polypay_plus_system.sql
    02_polypay_plus_credit.sql
    03_polypay_plus_mall.sql
    04_polypay_plus_risk.sql
  postgresql/13.6-14.2/
    01_polypay_plus_system.sql
    02_polypay_plus_credit.sql
    03_polypay_plus_mall.sql
    04_polypay_plus_risk.sql
  oracle/12c/
    01_polypay_plus_system.sql
    02_polypay_plus_credit.sql
    03_polypay_plus_mall.sql
    04_polypay_plus_risk.sql
  legacy/
```

- 目录按方言和仓库声明的目标版本分组；PostgreSQL 一份脚本须兼容 13.6 与 14.2。
- 文件名使用实际物理库名，`01` 到 `04` 同时表达推荐执行顺序：先 system，再 credit、mall、risk。
- 每个脚本顶部写清方言、版本、物理库、逻辑库映射、破坏性提示和前置连接要求。
- 脚本按当前连接的数据库执行，不在脚本内 `DROP DATABASE` 或创建账号；README 说明创建四个数据库的前置命令、字符集/排序规则和最小权限。
- 旧文件按原相对结构移入 `legacy/`，只用于追溯，不作为执行入口。备选方案是保留原目录并加“已废弃”标记，但容易与新脚本混用，因此不选。

### D2：单库作用域与最终结构合并

- 以当前 MySQL 基线 + 全部有效增量 + 现有 Java 实体/Mapper 为准建立最终表清单，逐项核对基线已包含的字段和索引，避免把旧增量重复合并。
- 用结构清单记录来源文件、最终归属的方言/数据库/表，确保每条增量要么合并、要么明确判定为历史升级/回滚材料。
- payment-channel 拆开：`credit_payment_*`、`repay_apply.period_no` 归 credit；`mall_order` 首付字段与索引归 mall。任何脚本不出现对其他业务库表的 DML/DDL。
- system 合并 cloud、job、AI、workflow，共享对象只保留一份，例如 `undo_log`、Oracle 序列与索引。
- PostgreSQL/Oracle 以 MySQL 最终业务结构补齐缺失的表、列、索引、约束和注释，并采用各库现有脚本的类型风格。例如 MySQL `bigint` → PostgreSQL `int8`/`bigint`、Oracle `NUMBER(19)`；MySQL `text/longtext` → PostgreSQL `text`、Oracle `CLOB`；时间、金额精度和默认值逐列对照，不能只保证表名一致。
- 不使用 `CREATE TABLE IF NOT EXISTS` 保留旧结构；最终定义直接是完整表结构，避免需要后续 `ALTER` 才能达到最新状态。

### D3：按对象清理并重建

每个重建脚本按固定顺序分节：

1. 清理：按依赖逆序对每张管理表执行 `DROP TABLE IF EXISTS`；清理不再属于最终模型的已知旧对象；对独立函数、触发器、序列分别做存在性清理。
2. 建表：只写最终 `CREATE TABLE`、约束与索引。
3. 非表对象：创建独立索引、函数、触发器、序列。
4. 初始化数据：写最终种子数据。

方言细节：

- PostgreSQL 13.6 不支持 `CREATE OR REPLACE TRIGGER` 的 14+ 语法，统一用 `DROP TRIGGER IF EXISTS ... ON ...` 再 `CREATE TRIGGER`；函数用存在性删除后创建。
- Oracle 12c 对表可用 `DROP TABLE ... PURGE` 风格或现有约定；序列和触发器使用匿名 PL/SQL 块处理“不存在时忽略”，再创建，避免依赖当前对象是否存在。
- MySQL 8.4 通过显式 `DROP TABLE IF EXISTS` 清理，不依赖保留旧索引；如未来有外键，按依赖逆序删除并在脚本中显式处理，不默认依赖关闭检查。
- 不采用删库/删 schema 的方案：MySQL、PostgreSQL、Oracle 的权限模型不同，Oracle 删用户影响更大，也容易误伤非本项目对象。由脚本列出的管理对象清单负责清理；目标库必须专用于本项目。

### D4：种子数据与冲突处理

- 保留现有基线的初始化行（用户、角色、菜单、字典、客户端、任务/AI 默认数据等）及各功能脚本新增的菜单/字典/客户端配置，全部归入 system 重建脚本。
- 按表建立主键与唯一键清单；已知 `sys_dict_data` 的 `1762700000000000009` 冲突必须重新分配一个未被占用的 ID，并扫描其余多行 `INSERT` 可能漏掉的主键冲突。
- MySQL 的 `ON DUPLICATE KEY UPDATE`、时间函数和批量插入写法按方言改写为普通初始化插入；因为所有表已删除重建，不再需要冲突覆盖逻辑。
- system 种子按父菜单、字典类型、字典数据、角色/客户端等逻辑依赖顺序写入；业务库不写任何 `sys_*` 表。

### D5：业务库测试数据

- **固定口径**：credit、mall、risk 每张最终业务表在正式初始化数据之外额外写 10 条；system 只保留正式平台种子数据。测试记录数按实际最终表清单验证，不能因后续加表而默默漏表。
- **统一数据契约**：先定义一套与方言无关的逻辑测试数据集，记录每张表的 10 个业务键、外键/业务引用、枚举状态及预期行数；三种方言由同一契约生成各自 SQL，逻辑主键和关联关系保持一致，方便跨库对比。
- **确定性标识**：测试行使用明确预留的测试 ID 号段和 `test_` / `测试` 可识别标识，与正式种子 ID 扫描去重；三方言重复执行生成相同逻辑数据，不使用随机数或当前时间。
- **领域内关联**：测试数据按业务域组成一致的数据图，不能每表独立随机填充。主数据先于业务流水，业务流水先于支付/放款/还款/审计等记录；自关联、明细、关联表、唯一键和状态字段须同时满足约束。库存/金额汇总等派生字段若存在，应与明细一致。
- **敏感数据最小化**：客户、员工等账号与凭证类测试行使用停用状态或不可验证的占位凭证散列，并在说明中标注仅供结构/关联验证，不提供可登录口令；不写真实手机号、证件号、银行卡或外部供应商凭证。
- **存放位置**：测试数据作为各业务库重建脚本的最后一段，在表与非表对象创建之后执行；不新建跨库测试脚本，不影响 system 脚本。

### D6：验证

- 在真实的 MySQL 8.4.9、PostgreSQL 13.6、PostgreSQL 14.2 环境分别执行对应脚本，不能只用文本扫描代替执行。Oracle 脚本面向 12c R2+，实际执行使用经用户确认的兼容验证运行时 Oracle XE 21c；实际 Oracle 12.2 上线前必须再做同脚本冒烟。
- 每个脚本先验证空库首次执行，再验证已有数据和结构时能清理重建，以及连续执行两次成功。
- 导出实际数据库的表/列/索引/约束/触发器/序列清单和种子行数，与合并后的预期清单逐项比较；比较三种方言间同一业务库的表和关键列集合。
- 逐表验证 credit、mall、risk 在正式初始化数据之外的测试记录数恰为 10，验证唯一键、引用关系和状态约束；验证 system 的四类测试标识行数为 0。三种方言比较同一套逻辑测试键和业务关联，而非仅比较行数。
- 对依赖关键字段的服务或 Mapper 做启动/查询冒烟，验证最终结构不是“只建表成功但缺列”。

## Risks / Trade-offs

- **全环境执行会清空存量数据** → 文件名、脚本头部和 README 三处明示破坏性；旧增量脚本撤出入口；运维执行前须备份，误执行只能依赖备份恢复。
- **PostgreSQL/Oracle 补齐时产生语义偏差** → 以 MySQL 清单逐列映射，保留现有 PostgreSQL/Oracle 命名和类型习惯，并在多个真实版本执行与比对。
- **历史 SQL 自身存在冲突或漂移** → 合并前以 Java 实体/Mapper 和最近变更交叉核对，记录冲突处理（至少包括已知字典 ID 和重复对象），不机械拼接。
- **未知旧表残留** → 脚本明确列出所有历史已知表并清理；README 说明额外手工对象不在清扫范围，重建前应使用专用空库或确认没有未知对象。
- **所有环境默认带测试数据及伪凭证** → 测试记录全部带可识别标识并在 README 声明“非真实业务数据”；账号/凭证类记录停用或不可验证，禁止复制到真实业务环境使用。
- **跨表测试数据不满足业务约束** → 以领域数据图统一设计 10 条样本，三种方言共用逻辑键和关联，真库执行验证唯一键、引用、金额及状态一致性。
- **未来再次漂移** → 后续涉及表结构变更的变更须同步更新三个方言的重建脚本和结构清单，不再只追加零散增量。

## Migration Plan

1. 先完成 SQL 结构清单、跨库拆分清单、增量合并判定与种子冲突清单。
2. 先定义跨方言共用的业务库测试数据契约，再生成并评审 MySQL 四份脚本（含业务库每表 10 条测试记录），随后以 MySQL 最终结构为基准补齐 PostgreSQL、Oracle。
3. 在真实数据库执行验证并修正语法/类型问题，逐业务表核对测试记录数与关联一致性。
4. 最后归档旧脚本、更新 README 和当前文档引用，切换唯一执行入口。

若新脚本尚未验证，不归档旧脚本；验证通过后旧脚本由 Git 历史和 `legacy/` 保留。执行失败后的恢复方式是按变更前备份恢复目标数据库，而不是在原库上回滚新脚本。

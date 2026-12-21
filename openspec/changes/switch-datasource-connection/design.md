# Design

## Context

见 `proposal.md - Why`。`script/config/nacos/datasource.yml` 定义 8 个动态数据源，业务服务通过 `folypay-*.yml` 的 `${datasource.<name>.*}` 占位符引用；当前 8 个数据源都指向 `94.74.74.198:3306`。`script/config/nacos/seata-server.properties` 的 `store.db.*` 也指向同一旧库的 `polypay_plus_system`，仓库内 `seata.enabled` 为 `false`，但启用 Seata 时会读取这份配置。

`script/config/nacos/*` 是需复制到 Nacos 的配置副本，服务运行时从 Nacos 配置中心读取。分析阶段已用只读查询验证：`43.139.15.60:3306` 可连接，给定账号口令可登录，MySQL 版本为 `8.0.36`，`polypay_plus_system`、`polypay_plus_credit`、`polypay_plus_risk`、`polypay_plus_mall` 四个库均存在，沿用原 `useSSL=true` 等 JDBC 参数可连接。

## Goals / Non-Goals

**Goals:**

- 将全部应用数据源及 Seata DB store 的数据库访问统一切换到已确认的 `43.139.15.60:3306` 连接信息。
- 保持 8 个数据源名称、数据库名、现有 JDBC 查询参数以及 `seata-server.properties` 中其他 Seata 配置不变。
- 旧连接配置以 `#` 注释完整保留，可供人工回滚与审计；新配置为唯一生效配置。

**Non-Goals:**

- 不向 Nacos 配置中心发布配置，不重启或刷新任何运行中服务。
- 不修改业务代码、SQL 脚本、表结构或迁移数据；不清理其他明文密钥；不调整 SSL 等连接参数。
- 不修改本地 Docker、Oracle/PostgreSQL 示例配置或其他环境的连接配置。

## Decisions

### 1. 逐行注释旧值，在相同数据源键下写入新值

在 `datasource.yml` 的每个数据源下，先以 `# ` 注释旧的 `url`、`username`、`password` 行，再紧跟写入新值；不复制或重命名数据源键，避免同一 YAML 映射出现重复键或改变引用路径。`username` 新旧均为 `root`，仍按“旧配置保留”的要求注释旧行并重写生效行。

`seata-server.properties` 同样注释旧的 `store.db.url`、`store.db.user`、`store.db.password`，再写入相同 key 的新行；其他 `store.db.*` 及事务配置不动。

考虑过整段注释旧数据源并新增一份完整块，但会产生大段重复并增加后续维护成本，故不采用。

### 2. 只替换主机、端口与口令，保留全部 JDBC 参数

新 URL 使用 `jdbc:mysql://43.139.15.60:3306/<原数据库名>?<原查询串>`。现有 `useUnicode`、`characterEncoding`、`zeroDateTimeBehavior`、`useSSL=true`、`serverTimezone`、`rewriteBatchedStatements`、`allowPublicKeyRetrieval` 以及 `workflow` 额外的 `nullCatalogMeansCurrent=true` 全部原样保留。已用新库做过连接验证，当前参数组合可用；修改参数属于另一个连接调优问题，不在本次范围。

数据源与库名对应关系保持不变：

| 数据源 key | 数据库名 |
| --- | --- |
| `system-master`、`gen`、`job`、`ai`、`workflow` | `polypay_plus_system` |
| `credit` | `polypay_plus_credit` |
| `risk` | `polypay_plus_risk` |
| `mall` | `polypay_plus_mall` |

### 3. Seata 数据库配置一并切换

Seata 的 `store.db.url` 使用同一系统库。若只改应用数据源而保留旧 Seata 配置，启用 Seata 后事务协调器仍访问旧库，因此本次同步修改。其当前 `seata.enabled=false` 只影响是否启用，不影响切换的正确性。

### 4. 仓库配置交付与运行发布分离

本变更只修改仓库内 Nacos 配置副本。实际运行值在 Nacos（namespace `ef5c3a33-ec64-43f9-b148-8d23d1e5f727`、group `DEFAULT_GROUP`）中；发布前需将待发布内容与当前 Nacos 值对比，完整发布 `datasource.yml` 与 `seata-server.properties`，再按服务启动方式重启或刷新并验证连接。

## Risks / Trade-offs

- [旧配置以注释保留，旧口令仍留在仓库文件中] → 这是本次“注释不删”的明确要求；新口令同样以明文写入配置。后续由配置安全专项迁移密钥管理并轮换，本文档与提交信息不复述口令。
- [新库 MySQL 版本/SSL 行为与旧库有差异] → 已验证当前 JDBC 参数可连接新库；服务重启后用健康检查与日志确认连接池正常，必要时单独调整 JDBC 参数。
- [只改仓库文件但运行服务仍读 Nacos 旧值] → 在迁移步骤中明确发布与重启的动作，并记录发布前对 Nacos 当前值的对比；若本环境无法访问 Nacos，则仅交付仓库配置并告知未完成运行切换。
- [Nacos 线上配置可能已与仓库副本不同，整份覆盖会丢失线上改动] → 发布前先拉取线上值对比；若不一致，只同步本次数据源相关变更或先确认线上改动。
- [新库存在但数据/权限未完整就绪] → 已只读确认四个库存在且可查询系统库 `sys_menu`；完整业务验收不在本次范围，重启后按服务回归。

## Migration Plan

1. 记录修改前的两份配置文件内容（Git 可回滚，且旧值以注释保留）。
2. 在 `script/config/nacos/datasource.yml` 逐数据源注释旧 `url`/`username`/`password` 并写入新值；在 `script/config/nacos/seata-server.properties` 对 `store.db.url`/`user`/`password` 做同样处理。
3. 解析校验 YAML/properties：8 个数据源 key 保留，生效 URL 的数据库名与原映射一致；仅注释行含旧主机 `94.74.74.198`；Seata 生效值指向 `43.139.15.60:3306/polypay_plus_system`。
4. 运行切换时先把两份文件内容同步到 Nacos 对应 data-id（发布前对比线上值），再重启相关服务；验证数据源初始化无连接错误，Seata 启用时验证事务库连接。
5. 回滚：取消旧行注释、注释新行（恢复上一份文件），同步回 Nacos 并重启服务。

## Open Questions

无。

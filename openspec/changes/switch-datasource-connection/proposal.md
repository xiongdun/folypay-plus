# Proposal

## Why

当前全部服务数据源及 Seata 事务库仍连接旧 MySQL `94.74.74.198:3306`。需要按已确认的连接信息统一切换到 `43.139.15.60:3306`，同时保留原有配置行以便回滚和审计；数据源名称、数据库名称及 JDBC 查询参数均保持不变。

## What Changes

- 修改 `script/config/nacos/datasource.yml` 中全部 8 个数据源（`system-master`、`gen`、`job`、`ai`、`workflow`、`credit`、`risk`、`mall`）的连接主机与口令：旧 `url`、`username`、`password` 行前加 `#` 注释保留，在其下写入指向 `43.139.15.60:3306` 的新值；数据源 key、数据库名和 JDBC 查询参数不变。
- 修改 `script/config/nacos/seata-server.properties` 的 `store.db.url`、`store.db.user`、`store.db.password`：旧行以 `#` 注释保留，新值指向同一新库的 `polypay_plus_system`。
- 不删除旧配置，不修改业务代码、SQL、数据库结构、数据源名称、数据库名称及引用数据源的占位符。
- 本变更只更新仓库内的 Nacos 配置副本，不包含向 Nacos 配置中心发布或重启服务；实际切换时需将相同内容同步到 Nacos 再重启或刷新服务。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

无。

> 本变更声明 `skip_specs: true`：仅切换外部数据库连接配置，不改变任何业务行为、接口或契约。

## Impact

- 配置：`script/config/nacos/datasource.yml`、`script/config/nacos/seata-server.properties`。
- 运行：使用 `datasource.*` 的 system、resource、gen、job、ai、workflow、credit、risk、mall 服务，以及启用后的 Seata TC。
- 数据：新库 `43.139.15.60:3306` 上的 `polypay_plus_system`、`polypay_plus_credit`、`polypay_plus_risk`、`polypay_plus_mall`；不执行建表或数据迁移。
- 安全：口令仍以明文形式保存在 Nacos 配置副本中；按要求注释保留的旧行也会继续保留旧口令，后续应另行迁移到密钥管理并轮换。

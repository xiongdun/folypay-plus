# Tasks

## 1. 应用数据源配置切换

- [x] 1.1 修改 `script/config/nacos/datasource.yml`：为 `system-master`、`gen`、`job`、`ai`、`workflow`、`credit`、`risk`、`mall` 的旧 `url`、`username`、`password` 行逐行加 `# ` 注释并保留，在对应数据源 key 下写入指向 `43.139.15.60:3306` 的新值（用户 `root`、给定口令）；数据库名、数据源 key 及全部 JDBC 查询参数不变。验证：YAML 可解析，8 个数据源 key 与数据库映射未变，所有生效 URL 均指向 `43.139.15.60:3306`，旧主机只在注释行出现。
- [x] 1.2 核对服务配置中的 `${datasource.*}` 引用与 `datasource.yml` 的 8 个 key 全部匹配，且没有任何服务级配置仍直接携带旧主机。验证：只读扫描 `script/config/nacos`，所有引用命中、这两个配置文件之外无旧主机旧配置需要改动。

## 2. Seata 数据库配置切换

- [x] 2.1 修改 `script/config/nacos/seata-server.properties`：旧 `store.db.url`、`store.db.user`、`store.db.password` 行加 `#` 注释保留，新行指向 `43.139.15.60:3306/polypay_plus_system`、用户 `root` 及给定口令；其他 Seata 配置不变。验证：读取 properties 后生效的 `store.db.url` 指向新库 `polypay_plus_system`，旧 URL 和旧口令只出现在注释行。

## 3. 跨配置一致性校验

- [x] 3.1 对两份配置做跨文件静态校验：`datasource.yml` 的 8 个生效 URL 主机端口均为 `43.139.15.60:3306`，四个数据库名保持不变；`seata-server.properties` 的 `store.db.url` 指向同一新主机与 `polypay_plus_system`；除注释旧行和新增值外无删除；`git diff --check` 无空白错误。验证：检查脚本输出生效配置数量、主机与库名映射、旧主机仅注释行出现、diff 仅有预期变更。
- [x] 3.2 使用修改后配置中的 JDBC URL（含原查询参数）和凭据只读冒烟：连接 `polypay_plus_system`、`polypay_plus_credit`、`polypay_plus_risk`、`polypay_plus_mall`，执行 `SELECT 1` 并读取版本。验证：四个库均连接成功，版本为 MySQL 8.x。

## Workflow follow-up

- 运行环境发布不在本变更范围内：如需让运行中服务生效，将这两份文件内容同步到 Nacos（namespace `ef5c3a33-ec64-43f9-b148-8d23d1e5f727`、group `DEFAULT_GROUP`）并重启相关服务验证。
- 评审满足后归档该变更并验证归档结果。

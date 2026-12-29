# folypay-mcp-db

面向测试环境的数据库只读查询 MCP 服务，供 Claude Code 等 MCP 客户端在写代码、排查问题时直接查询 `system / credit / risk / mall` 四个业务库的表结构与数据。

- 传输协议：MCP Streamable HTTP，端点 `POST /mcp`，端口 `9290`
- 端点鉴权：请求头 `X-API-Key`
- Nacos MCP Registry：启动时注册为 `folypay-mcp-db`（`DIRECT` 端点），正常停止时注销端点
- 工具：`list_datasources`、`list_tables`、`describe_table`、`query`

## 安全约束

- 数据库连接必须使用**专用只读 MySQL 账号**，禁止复用业务或 root 账号。
- 仅允许单条 `SELECT` / `WITH` 查询，由 JSqlParser AST 与词法规则双重校验；拒绝写操作、DDL、多语句、`FOR UPDATE`、`INTO OUTFILE`、`SLEEP`/`LOAD_FILE`/`GET_LOCK` 等。
- 单次查询默认最多 200 行（硬上限 200）、超时 10 秒（硬上限 10 秒）、单元格超过 4096 字符截断。
- 结果按列名脱敏并复用 `folypay-common-sensitive` 的 `SensitiveStrategy`（手机号、身份证、银行卡、密码、令牌、邮箱、姓名等），可通过 `folypay.mcp.mask.extra-rules` 扩展。
- 审计日志 logger 为 `MCP_DB_AUDIT`，记录工具、数据源、SQL/表名、耗时、行数、截断、脱敏列数与成功/拒绝/失败原因；不记录结果数据。
- 仓库中不提交任何明文密钥，API Key 与数据库凭证均通过环境变量注入。

## 环境变量

| 变量 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- |
| `MCP_DB_API_KEY` | 是 | 无 | MCP 端点 `X-API-Key` 鉴权令牌；为空时启动失败 |
| `MCP_DB_USERNAME` | 是（数据库开启时） | 无 | 只读 MySQL 账号 |
| `MCP_DB_PASSWORD` | 是（数据库开启时） | 无 | 只读 MySQL 密码 |
| `MCP_DB_HOST` | 否 | `43.139.15.60` | MySQL 地址 |
| `MCP_DB_PORT` | 否 | `3306` | MySQL 端口 |
| `MCP_DB_NAME_SYSTEM` / `_CREDIT` / `_RISK` / `_MALL` | 否 | `polypay_plus_*` | 各数据源库名 |
| `MCP_DB_ENABLED` | 否 | `true` | 设为 `false` 时不创建数据库连接池（用于本地无库冒烟） |
| `MCP_NACOS_REGISTRY_ENABLED` | 否 | `true` | 是否注册到 Nacos MCP Registry |
| `MCP_DB_ADVERTISE_ADDRESS` | 否 | `149.232.136.182` | 注册到 Nacos 的 DIRECT 端点地址 |
| `MCP_DB_ADVERTISE_PORT` | 否 | `9290` | 注册到 Nacos 的 DIRECT 端点端口 |

Nacos 服务地址、账号、命名空间沿用 `application.yml` 中的资源过滤配置，命名空间为 `ef5c3a33-ec64-43f9-b148-8d23d1e5f727`。

## 只读账号授权参考

```sql
CREATE USER 'folypay_mcp_ro'@'%' IDENTIFIED BY '<强密码>';
GRANT SELECT ON polypay_plus_system.* TO 'folypay_mcp_ro'@'%';
GRANT SELECT ON polypay_plus_credit.* TO 'folypay_mcp_ro'@'%';
GRANT SELECT ON polypay_plus_risk.*   TO 'folypay_mcp_ro'@'%';
GRANT SELECT ON polypay_plus_mall.*   TO 'folypay_mcp_ro'@'%';
FLUSH PRIVILEGES;
```

## 构建与启动

```bash
# 运行单元测试
sh mvnw -pl folypay-visual/folypay-mcp-db test

# 打包
sh mvnw -pl folypay-visual/folypay-mcp-db -DskipTests package

# 本地启动（关闭数据库与 Nacos 注册用于冒烟）
MCP_DB_API_KEY=test-key MCP_DB_ENABLED=false MCP_NACOS_REGISTRY_ENABLED=false \
  java -jar folypay-visual/folypay-mcp-db/target/folypay-mcp-db.jar
```

## 测试机部署

部署脚本与 compose 已包含 `folypay-mcp-db` 服务，敏感变量通过宿主机环境变量注入：

```bash
export MCP_DB_API_KEY="<MCP 客户端访问令牌>"
export MCP_DB_USERNAME="<只读 MySQL 账号>"
export MCP_DB_PASSWORD="<只读 MySQL 密码>"

bash script/docker/release.sh --services folypay-mcp-db --up
```

启动后可在 Nacos 控制台 `MCP 服务管理`（命名空间 `ef5c3a33-ec64-43f9-b148-8d23d1e5f727`）确认 `folypay-mcp-db` 及 4 个工具。

## Claude Code 接入

仓库根目录 `.mcp.json` 已声明 `folypay-mcp-db` HTTP MCP 服务，`X-API-Key` 通过 `${FOLYPAY_MCP_DB_TOKEN}` 展开，不包含明文密钥：

```json
{
  "mcpServers": {
    "folypay-mcp-db": {
      "type": "http",
      "url": "http://149.232.136.182:9290/mcp",
      "headers": {
        "X-API-Key": "${FOLYPAY_MCP_DB_TOKEN}"
      }
    }
  }
}
```

使用前在本机设置与部署端 `MCP_DB_API_KEY` 相同的令牌：

```bash
export FOLYPAY_MCP_DB_TOKEN="<与 MCP_DB_API_KEY 相同>"
```

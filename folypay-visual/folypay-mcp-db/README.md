# folypay-mcp-db

面向测试环境的数据库只读查询 MCP 服务，供 Claude Code 等 MCP 客户端在写代码、排查问题时直接查询 `system / credit / risk / mall` 四个业务库的表结构与数据。

- 传输协议：MCP Streamable HTTP，端点 `POST /mcp`，端口 `9290`
- 端点鉴权：请求头 `X-API-Key`
- Nacos MCP Registry：启动时注册为 `folypay-mcp-db`（`DIRECT` 端点），正常停止时注销端点；**Nacos 工具目录只发布 4 个数据库查询工具**
- 数据库查询工具：`list_datasources`、`list_tables`、`describe_table`、`query`
- 运维工具（`MCP_OPS_ENABLED=true` 时开启，默认关闭）：`list_services`、`service_status`、`tail_logs`、`search_logs`、`restart_service`、`deploy_service`

## 安全约束

- 数据库连接必须使用**专用只读 MySQL 账号**，禁止复用业务或 root 账号。
- 仅允许单条 `SELECT` / `WITH` 查询，由 JSqlParser AST 与词法规则双重校验；拒绝写操作、DDL、多语句、`FOR UPDATE`、`INTO OUTFILE`、`SLEEP`/`LOAD_FILE`/`GET_LOCK` 等。
- 单次查询默认最多 200 行（硬上限 200）、超时 10 秒（硬上限 10 秒）、单元格超过 4096 字符截断。
- 结果按列名脱敏并复用 `folypay-common-sensitive` 的 `SensitiveStrategy`（手机号、身份证、银行卡、密码、令牌、邮箱、姓名等），可通过 `folypay.mcp.mask.extra-rules` 扩展。
- 审计日志 logger 为 `MCP_DB_AUDIT`，记录工具、数据源、SQL/表名、耗时、行数、截断、脱敏列数与成功/拒绝/失败原因；不记录结果数据。
- 运维工具仅限测试环境使用，只接受白名单服务名称和固定命令参数，不提供任意 shell、任意路径或任意脚本执行。
- 运维工具需要挂载宿主机 Docker socket、只读日志目录和测试机代码目录；该权限等价于测试机 root，`MCP_OPS_ENABLED` 默认关闭，请勿在生产环境开启，并建议通过防火墙限制 9290 来源。
- 运维日志读取限制行数、字符数和超时，拒绝路径越界，并对 Authorization、password、token 等明显凭证脱敏。
- 运维审计 logger 为 `MCP_OPS_AUDIT`，记录工具、服务、参数摘要、耗时与结果，不记录完整日志或凭证。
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
| `MCP_OPS_ENABLED` | 否 | `false` | 是否启用运维工具；关闭时不暴露运维工具且不注册运维 Bean |
| `MCP_OPS_LOG_ROOT` | 否 | `/host/folypay` | 容器内日志根目录（宿主机 `/folypay` 的只读挂载点） |
| `MCP_OPS_REPO_DIR` | 否 | `/workspace/folypay-plus` | 容器内测试机代码仓库目录 |
| `MCP_OPS_REPO_HOST_DIR` | 启用运维时必填（部署脚本使用） | 无 | 宿主机测试机代码仓库目录，`release.sh` 将其挂载到 `MCP_OPS_REPO_DIR` |
| `MCP_OPS_BRANCH` | 否 | `dev` | 测试机发布分支；不一致时拒绝发布 |
| `MCP_OPS_SERVICES` | 启用运维时必填 | 空（全部拒绝） | 运维服务白名单，逗号分隔，例如 `folypay-mall,folypay-system` |
| `MCP_OPS_COMMAND_TIMEOUT_SECONDS` | 否 | `30` | Docker 状态类命令超时秒数 |
| `MCP_OPS_LOG_TIMEOUT_SECONDS` | 否 | `10` | 日志查询超时秒数 |
| `MCP_OPS_LOG_MAX_LINES` | 否 | `200` | 日志单次最大返回行数（硬上限 500） |
| `MCP_OPS_LOG_MAX_CHARS` | 否 | `20000` | 日志单次最大返回字符数（硬上限 50000） |
| `MCP_OPS_DEPLOY_TIMEOUT_SECONDS` | 否 | `1800` | 发布命令超时秒数 |
| `MCP_OPS_DEPLOY_OUTPUT_MAX_CHARS` | 否 | `20000` | 发布结果最大返回字符数（硬上限 50000） |

运维参数在 `application.yml` 中对应 `folypay.mcp.ops.*` 配置前缀。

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

### 启用运维工具

仅在测试环境启用，建议白名单只包含允许自动发布的业务服务（不要包含 `folypay-mcp-db` 自身）：

```bash
export MCP_DB_API_KEY="<MCP 客户端访问令牌>"
export MCP_DB_USERNAME="<只读 MySQL 账号>"
export MCP_DB_PASSWORD="<只读 MySQL 密码>"

export MCP_OPS_ENABLED=true
export MCP_OPS_REPO_HOST_DIR="/root/folypay-plus"   # 测试机实际代码仓库目录
export MCP_OPS_REPO_DIR="/workspace/folypay-plus"     # 容器内挂载路径
export MCP_OPS_BRANCH="dev"
export MCP_OPS_SERVICES="folypay-mall,folypay-system"

bash script/docker/release.sh --services folypay-mcp-db --up
```

启用运维后 `release.sh` 会自动追加以下挂载：

- `/var/run/docker.sock:/var/run/docker.sock`
- `/folypay:/host/folypay:ro`
- `${MCP_OPS_REPO_HOST_DIR}:${MCP_OPS_REPO_DIR}`

`folypay-mcp-db` 自身不能通过 `deploy_service` 发布或通过 `restart_service` 重启（会中断当前 MCP 容器），首次上线或升级该服务需人工执行部署命令。

启动后可在 Nacos 控制台 `MCP 服务管理`（命名空间 `ef5c3a33-ec64-43f9-b148-8d23d1e5f727`）确认 `folypay-mcp-db` 及 4 个数据库查询工具；Nacos 不会显示运维工具。直连 `/mcp` 且启用运维时应看到 10 个工具（4 个查询 + 6 个运维）。

## 运维工具说明

| 工具 | 说明 |
| --- | --- |
| `list_services` | 列出测试机白名单服务容器名称、状态、镜像与端口 |
| `service_status` | 查看白名单服务容器状态、重启次数、健康状态与镜像 |
| `tail_logs` | 查看白名单服务最近应用日志，支持 `file`（`console.log`、`error.log`、`info.log`）和 `lines` |
| `search_logs` | 按 `keyword`、`minutes`、`maxMatches`、`file` 在白名单服务日志中检索 |
| `restart_service` | 轻量重启白名单服务容器，固定执行 `docker restart <service>`，不拉取代码、不重建镜像 |
| `deploy_service` | 校验代码目录干净与分支匹配后执行 `git pull --ff-only` 和固定 `script/docker/release.sh --services <service> --up`，可选 `expectedCommit` 校验 HEAD |

日志工具返回行数、字符数、超时均受上限保护，超限会标记 `truncated` 并脱敏明显凭证；所有调用写入 `MCP_OPS_AUDIT`。`deploy_service` 输出限制在尾部字符数内，失败返回退出码、摘要和输出尾部，不自动无限重试。

### 全自动排查与发布流程

1. Claude Code 本机修改代码并运行本地测试；
2. 提交并推送代码到测试机部署分支；
3. 调用 `deploy_service(service, expectedCommit)` 校验工作区/分支/预期提交，测试机拉取代码并重建服务；
4. 通过 `service_status`、`tail_logs`、`search_logs` 与数据库查询工具复核发布结果。

### compose 启用运维

基础 `script/docker/docker-compose.yml` 默认不挂载 Docker socket。需要 compose 管理运维容器时使用运维覆盖文件：

```bash
export MCP_OPS_REPO_HOST_DIR="/root/folypay-plus"
export MCP_OPS_SERVICES="folypay-mall,folypay-system"
docker compose -f script/docker/docker-compose.yml -f script/docker/docker-compose.ops.yml up -d folypay-mcp-db
```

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

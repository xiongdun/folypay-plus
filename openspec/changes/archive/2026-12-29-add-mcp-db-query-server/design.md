# Design

## Context

- 测试机 Nacos 为 3.3.0，`ai_enabled=true`、`auth_enabled=true`，业务命名空间 `ef5c3a33-ec64-43f9-b148-8d23d1e5f727`，当前无 MCP 服务。
- 项目已有 `folypay-common-mcp`（Spring AI 2.0.2 的 `spring-ai-starter-mcp-server-webmvc` + `spring-ai-starter-mcp-client`）、`folypay-common-nacos`（含 nacos-client 3.3.0）、`folypay-common-sensitive`（`SensitiveStrategy` 脱敏枚举）和 `folypay-example/folypay-demo` 的 `@McpTool` 示例。
- 测试环境 4 个业务库位于同一 MySQL 实例 `43.139.15.60:3306`：`polypay_plus_system`、`polypay_plus_credit`、`polypay_plus_risk`、`polypay_plus_mall`；现有配置使用 root，MCP 服务必须使用专用只读账号。
- 本地 `nacos-client:3.3.0` 内置 `NacosAiService`（`com.alibaba.nacos.api.ai.AiService`），可直接调用 `releaseMcpServer` / `registerMcpServerEndpoint` / `deregisterMcpServerEndpoint`，无需引入 `spring-ai-alibaba-starter-mcp-registry`。
- 本地已有 `jsqlparser:5.4`（经 `mybatis-plus-jsqlparser` 传递引入）。

## Goals / Non-Goals

**Goals:**

- 新增独立轻量服务 `folypay-mcp-db`，复用项目现有 MCP/脱敏/Nacos 依赖，不改动任何业务模块。
- 提供四个只读工具，并在服务进程内完成 SQL 校验、行数/超时限制、按列名脱敏与审计。
- 通过 `nacos-client` 内置 AI API 在启动时注册 MCP 服务与工具 Schema，正常停止时注销。
- 支持测试机 Docker 部署，Claude Code 通过仓库根 `.mcp.json` 直连。

**Non-Goals:**

- 不提供写操作、DDL、存储过程、跨库 JOIN、慢查询分析或 SQL 调优建议。
- 不接入生产环境，不代理其他 MCP 服务，不部署 `nacos-mcp-router`。
- 不做基于用户的细粒度权限或按表/行级授权（由只读账号与库范围控制）。

## Decisions

### 独立模块放在 `folypay-visual/folypay-mcp-db`

这是开发/运维工具服务，与业务域无关，放在 `folypay-visual` 下（与 `folypay-monitor`、`folypay-snailai-server` 同类）。端口默认 `9290`，包名 `com.folypay.mcpdb`，`spring.application.name=folypay-mcp-db`。不复用 `folypay-demo` 或 `folypay-ai` 宿主，避免把数据库只读入口混入业务服务。

### 数据源：4 个只读 Hikari 池，固定库映射

按 `system / credit / risk / mall` 四个名称分别创建只读 `HikariDataSource`（`readOnly=true`），通过 `JdbcTemplate` 执行。连接信息用 `folypay.mcp.db.*` 配置：主机、端口、4 个库名，以及 `MCP_DB_USERNAME` / `MCP_DB_PASSWORD` 环境变量注入的只读账号。不引入 `dynamic-datasource` / `folypay-common-mybatis`，避免把业务 ORM、权限上下文带进独立工具服务。元数据查询（`list_tables`、`describe_table`）直接查 `information_schema` 并用参数绑定。

### SQL 守卫：JSqlParser AST + JDBC 只读双层防护

`query` 工具先按分号判断单语句并调用 `CCJSqlParserUtil.parse`，要求 AST 为 `Select`（含 `PlainSelect`、`SetOperationList`、`WithItem` 等），拒绝 `FOR UPDATE`、`INTO OUTFILE`、危险函数调用（`sleep`、`benchmark`、`load_file`、`get_lock`、`release_lock`、`master_pos_wait` 等）；再通过 JDBC `Connection.setReadOnly(true)` + 只读账号作为第二层防护。仅靠正则无法可靠处理注释、嵌套和函数调用，因此选用 AST 解析。

行数限制通过 `Statement.setMaxRows(maxRows + 1)` + 只读到 `maxRows + 1` 行判断截断，不改写用户 SQL（避免破坏 `ORDER BY`、聚合或 `WITH`）；单列值超过 4 KB 截断并标记。超时通过 `Statement.setQueryTimeout(10)`，超时后返回明确错误且不返回部分结果。

### 脱敏：按结果列名匹配 `SensitiveStrategy`

在 `ResultSet` 转结果时按列标签（小写，去掉下划线归一化后匹配）套用规则表：`phone/mobile` → `PHONE`，`id_card/idcard/cert_no` → `ID_CARD`，`bank_card/card_no/account_no` → `BANK_CARD`，`password/passwd/pwd` → `PASSWORD`，`token/secret/private_key` → `MASK_HIGH_SECURITY`，`email` → `EMAIL`。规则表可配置扩展，默认保守命中；只对字符串或可转字符串值脱敏。直接复用 `SensitiveStrategy.desensitizer()`，不重写脱敏算法。`describe_table` 只返回元数据不返回业务数据，但也对示例值类字段（无）不做额外处理。

### 鉴权：Servlet Filter 拦截 `/mcp`

使用 `OncePerRequestFilter` 校验请求头 `X-API-Key` 与 `folypay.mcp.api-key`（来自 `MCP_DB_API_KEY`）一致性，不匹配返回 401 JSON。不引入 Sa-Token/Security 完整框架，避免与独立服务场景耦合。若启用鉴权但环境变量为空则启动失败（fail fast），防止裸奔。Nacos `securitySchemes` 中只声明 `apiKey` 类型与 header 名称，不写入默认凭证，避免密钥落在 Nacos。

### Nacos 注册：`NacosAiService` + 复用 MCP 工具 Schema

新建 `McpNacosRegistrar`：

- 以 `serverAddr / namespace / username / password` 构造 `NacosAiService`（使用项目配置的 Nacos 地址、账号密码与命名空间）。
- 从 Spring 容器注入的 `List<McpServerFeatures.SyncToolSpecification>` 读取已扫描 `@McpTool` 的 `McpSchema.Tool`（`name/description/inputSchema` Map），映射为 Nacos `McpTool`，保证注册 Schema 与 MCP 实际暴露一致，不手写重复定义。
- `McpServerBasicInfo`：`name=folypay-mcp-db`、`protocol=streamable`、描述、版本取 `project.version`、能力 `TOOL`。
- `McpEndpointSpec`：`type=DIRECT`，`data` 为 `address`（默认 `149.232.136.182`，可配 `folypay.mcp.nacos.advertise-address`）与 `port`（默认 `9290`）。
- 在 `ApplicationReadyEvent` 注册；`@PreDestroy` 或 `ContextClosedEvent` 时调用 `deregisterMcpServerEndpoint` 并 `shutdown()`。注册异常只记录 error 日志，不阻断服务启动。开关 `folypay.mcp.nacos.enabled` 默认开启，本地调试可关闭。
- 保留 Nacos 服务发现注册（项目常规能力）与 MCP Registry 注册并存；MCP 端点使用 DIRECT 地址，Claude Code 与 Nacos 网关都按该地址访问。

### 部署与 Claude Code 接入

- `Dockerfile` 沿用 `folypay-demo` 模式；`script/docker/release.sh` 增加 `folypay-mcp-db|folypay-visual/folypay-mcp-db|yes` 与 `deploy_service` 端口 9290 及环境变量透传（`MCP_DB_API_KEY`、`MCP_DB_USERNAME`、`MCP_DB_PASSWORD`、`MCP_DB_HOST`、`MCP_DB_PORT`、`MCP_DB_ADVERTISE_ADDRESS`）；`docker-compose.yml` 增加同名服务。
- 仓库根 `.mcp.json` 声明 `folypay-mcp-db`：`type: http`、`url: http://149.232.136.182:9290/mcp`、`headers.X-API-Key: ${FOLYPAY_MCP_DB_TOKEN}`；不提交任何密钥。

## Risks / Trade-offs

- [公网测试机暴露数据库查询入口] → API Key 必填、专用只读账号、只允许 SELECT、单次行数/耗时/返回体受限；仍建议后续通过防火墙限制来源 IP 或改为内网访问。
- [AI 生成大查询拖慢数据库] → `setQueryTimeout(10)` + `setMaxRows(maxRows+1)`；`information_schema` 查询同样受超时限制。
- [脱敏规则误判或漏判] → 规则集中在配置类，可按列名扩展；默认覆盖常见敏感列；不提供关闭脱敏的开关。
- [Nacos 注册版本兼容校验] → 工具 Schema 变更时同时升级 `folypay.mcp.server.version`（默认取 `project.version`）；同版本重复注册保持兼容，失败只记日志不影响服务。
- [Nacos 中直接注册的端点不会主动健康检查] → Claude Code 直连端点，不可用时直接失败可见；如后续需要统一入口再启用 nacos-mcp-router 或健康探测。

## Migration Plan

1. 在测试机 MySQL 创建只读账号并授予 4 个库的 `SELECT` 权限。
2. 打包并发布 `folypay-mcp-db` 镜像到测试机，注入 `MCP_DB_USERNAME`、`MCP_DB_PASSWORD`、`MCP_DB_API_KEY` 环境变量。
3. 启动后确认 Nacos 控制台 MCP 服务管理出现 `folypay-mcp-db` 与 4 个工具，且 `/mcp` 无 Key 返回 401。
4. 本机设置 `FOLYPAY_MCP_DB_TOKEN` 后启动 Claude Code，验证 4 个工具。
5. 回滚：停止并移除容器，Nacos 中注销/删除 MCP 服务即可；不影响现有业务服务与表结构。

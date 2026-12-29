# Proposal

## Why

编写代码和排查问题时，需要反复确认业务数据真实状态（订单、授信、风控、商城等），目前只能人工连库或让接口调用方代查，效率低且难以保证只读与脱敏。Nacos 3.3.0 已启用 MCP 注册能力，项目已有 Spring AI MCP 服务端基础，适合提供一个受控的数据库只读查询 MCP 服务，让 Claude 等 AI 客户端直接查询测试环境数据。

## What Changes

- 新增 `folypay-mcp-db` 独立服务模块，基于 Spring AI MCP Server（Streamable HTTP `/mcp`），复用 `folypay-common-mcp` 暴露数据库查询工具：数据源列表、表列表、表结构、只读 SQL 查询。
- 服务连接测试环境 MySQL 的 4 个业务库（`polypay_plus_system`、`polypay_plus_credit`、`polypay_plus_risk`、`polypay_plus_mall`），仅使用专用只读账号。
- 为 AI 查询增加安全边界：仅允许单条只读 `SELECT/WITH` 语句、限制返回行数与查询超时、按列名对敏感字段脱敏、记录查询审计日志、MCP 端点要求 API Key 鉴权。
- 服务启动时通过 `nacos-client 3.3.0` 内置的 MCP 注册 API 自动注册到 Nacos MCP Registry（namespace `ef5c3a33-ec64-43f9-b148-8d23d1e5f727`），停止时注销端点。
- 提供测试机 Docker 部署定义（`release.sh`、`docker-compose.yml`），并在仓库提供 Claude Code 的 `.mcp.json` 直连配置模板（Token 由环境变量注入）。
- 不提供任何写操作、DDL 或跨库事务能力。

## Capabilities

### New Capabilities

- `tooling/mcp-db-query`: 面向开发与排障的数据库只读 MCP 查询服务，定义工具能力、只读与脱敏安全约束、Nacos MCP 注册与鉴权接入要求。

### Modified Capabilities

无。

## Impact

- 后端：新增 `folypay-visual/folypay-mcp-db` 模块；复用 `folypay-common-mcp`、`folypay-common-nacos`、`folypay-common-sensitive`，不改变现有业务模块。
- 基础设施：新增 Nacos MCP 服务注册项；测试机新增 9290 端口服务与只读数据库账号依赖。
- 开发工具链：仓库根新增 `.mcp.json`，Claude Code 通过 Streamable HTTP + API Key 直连该服务。

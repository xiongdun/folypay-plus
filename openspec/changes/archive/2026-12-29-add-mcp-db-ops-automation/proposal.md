# Proposal

## Why

当前测试环境出现问题后，需要人工登录 `ai-test` 查看容器状态与应用日志，分析并修改代码后还要再次登录服务器拉取代码、执行发布脚本，排查和验证链路长且强依赖人工操作。现有的 `folypay-mcp-db` 已接入 Claude Code 并能只读查询业务数据库，但缺少测试机服务状态、日志读取和发布能力，无法形成从报错到修复发布的自动闭环。

## What Changes

- 在 `folypay-mcp-db` 中新增受控运维工具：`list_services`、`service_status`、`tail_logs`、`search_logs`、`deploy_service`，使 Claude Code 可通过现有 MCP 连接查看测试机服务状态与应用日志。
- `deploy_service` 仅在服务白名单内工作，执行测试机代码目录的严格 `git pull --ff-only` 后调用固定的 `script/docker/release.sh --services <service> --up`，实现测试环境全自动发布；不提供任意 shell 命令、任意脚本路径或额外发布参数。
- 为 `folypay-mcp-db` 容器补充运维所需的宿主机 Docker socket、代码仓库目录与只读日志目录挂载，并增加运维开关、仓库目录、部署分支、预期提交和服务白名单配置。
- 保持 Nacos MCP Registry 只发布原有的 4 个数据库查询工具，新增运维工具不进入 Nacos 公开目录。
- 新增运维审计日志、日志输出规模与超时限制、服务白名单与日志路径边界校验，以及禁止通过自身工具发布 `folypay-mcp-db` 的自升级保护。

## Capabilities

### New Capabilities

- `tooling/mcp-ops-automation`: 测试环境服务状态查询、应用日志检索、白名单服务全自动发布以及对应的安全约束、审计和部署运行要求。

### Modified Capabilities

- `tooling/mcp-db-query`: 明确 Nacos MCP Registry 只发布 4 个数据库只读查询工具，运维工具不进入 Nacos 目录。

## Impact

- 代码：`folypay-visual/folypay-mcp-db` 新增运维工具与配置、审计和测试；`script/docker/release.sh`、`script/docker/docker-compose.yml`、相关 README 与 `.mcp.json` 说明按需更新。
- 运行环境：`folypay-mcp-db` 容器需挂载 Docker socket、测试机代码目录与只读日志目录，并具备 Docker CLI、git 等发布依赖，仅面向测试环境。
- MCP 接口：现有 `/mcp` 端点新增 5 个运维工具，鉴权仍使用 `X-API-Key`；Nacos MCP 目录保持只包含 4 个数据库查询工具。

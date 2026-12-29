# Design

## Context

现有 `folypay-mcp-db` 是基于 Spring AI 的 Streamable HTTP MCP 服务，已在测试机以容器方式运行，提供 4 个数据库只读查询工具，并通过 `X-API-Key` 鉴权、注册到 Nacos MCP Registry。测试机上的业务服务由 `script/docker/release.sh` 以 Docker 容器运行，应用日志挂载在宿主机 `/folypay/<服务短名>/logs` 下，发布脚本在测试机代码目录执行 Maven 打包、Docker 构建和容器重建。

本变更按用户选择扩展现有 `folypay-mcp-db`，在同一 MCP 端点增加运维工具，使 Claude Code 能直接完成状态查看、日志排查和测试环境发布。由于运维能力需要访问宿主机 Docker、日志目录和代码目录，安全边界比只读数据库查询更高，设计上采用固定工具、服务白名单、运维开关和独立审计来控制风险。

## Goals / Non-Goals

**Goals:**

- 在 `folypay-mcp-db` 中增加受控的 `list_services`、`service_status`、`tail_logs`、`search_logs`、`deploy_service` 工具。
- 支持在测试机代码目录执行严格的 `git pull --ff-only` 和白名单服务发布，发布结果有界返回。
- 日志读取有行数、字符数、超时和路径边界限制，并对明显凭证脱敏。
- Nacos MCP Registry 继续只展示 4 个数据库查询工具。
- 运维工具默认关闭，缺少配置时明确失败，不复用宿主机任意路径。

**Non-Goals:**

- 不提供任意 shell、任意命令执行或任意文件读取工具。
- 不支持生产环境自动发布，只面向测试环境 `ai-test`。
- 不支持通过 `deploy_service` 发布 `folypay-mcp-db` 自身（避免重建容器中断当前请求）。
- 不自动执行本地 `git commit` / `git push`；代码修复与推送由 Claude Code 在本机仓库按现有权限模型完成，发布工具负责测试机拉取和构建。

## Decisions

### 1. 在现有模块中以独立 ops 包和条件 Bean 扩展

- 在 `folypay-mcp-db` 新增 `com.folypay.mcpdb.ops` 包，包含运维配置、服务白名单、日志读取、命令执行、审计与 `@McpTool` 工具类。
- 新增配置前缀 `folypay.mcp.ops`（环境变量前缀 `MCP_OPS_`），`enabled` 默认 `false`；通过 `@ConditionalOnProperty` 只在启用时创建运维工具 Bean，关闭时不向 MCP 客户端暴露运维工具。
- 复用现有 `ApiKeyAuthFilter`、MCP 端点 `/mcp` 和 Spring AI `@McpTool` 机制，不新建端口或 Nacos 服务。
- 备选方案：新增独立 `folypay-mcp-ops` 服务。隔离更彻底，但不符合用户“扩展现有 mcp-db”的选择，且测试机多维护一个服务和端口。

### 2. 通过 Docker CLI 和挂载目录访问测试机资源

- `folypay-mcp-db` 容器在启用运维时增加挂载：
  - `/var/run/docker.sock:/var/run/docker.sock`：用于 `docker ps`、`docker inspect`、`docker logs` 和发布脚本中的 Docker 构建/运行。
  - 宿主机日志根目录 `/folypay:/host/folypay:ro`：用于只读读取各服务应用日志。
  - 宿主机代码目录 `${MCP_OPS_REPO_HOST_DIR}:${MCP_OPS_REPO_DIR}`：用于 `git pull` 和执行 `script/docker/release.sh`。
- Docker CLI、git、bash 在镜像中提供；`release.sh` 仍在容器内对挂载仓库执行 Maven 构建和 Docker 操作，因此需提高 `folypay-mcp-db` 的容器内存限制并配置足够的发布超时。
- 备选方案：只挂载日志目录不挂 Docker socket，只能读应用日志，无法查询容器状态和发布；不满足全自动发布目标。
- 备选方案：在宿主机部署独立 sidecar/agent 执行发布，隔离更好但增加部署组件和协议，本次不采用。

### 3. 固定服务白名单和固定命令参数

- 运维配置包含服务白名单 `folypay.mcp.ops.services`（逗号分隔环境变量 `MCP_OPS_SERVICES`），默认空表示拒绝所有服务；同时校验服务在 `release.sh` 支持范围内。
- 服务名到日志目录的映射与 `release.sh` 的挂载短名保持一致（例如 `folypay-mall` -> `mall/logs/folypay-mall`）。
- 所有外部命令通过 `ProcessBuilder` 以参数数组执行，不经过 shell 拼接：
  - `git -C <repoDir> status --porcelain`
  - `git -C <repoDir> rev-parse --abbrev-ref HEAD`
  - `git -C <repoDir> pull --ff-only`
  - `git -C <repoDir> rev-parse HEAD`
  - `bash <repoDir>/script/docker/release.sh --services <service> --up`
- `deploy_service` 在拉取前要求工作区干净且分支等于 `folypay.mcp.ops.branch`；可选 `expectedCommit` 在拉取后与 HEAD 前缀比对，不一致则不执行发布。
- 明确拒绝 `folypay-mcp-db` 自身发布。
- 备选方案：允许传入任意 shell 命令。灵活但会放大公网 MCP 端点的风险，不符合最小权限要求。

### 4. 日志读取限制与脱敏

- `tail_logs` 与 `search_logs` 仅允许读取白名单服务日志目录内的已知日志文件；路径经规范化后必须仍位于配置日志根目录内，防止路径穿越。
- 单次返回限制行数（默认 200，硬上限 500）、字符数（默认 20000，硬上限 50000）和执行超时（默认 10 秒）；超限返回截断标记。
- `search_logs` 按关键字匹配并限制时间范围和最大匹配数；返回匹配行及上下文摘要。
- 输出前对 Authorization、token、password、secret 等明显凭证模式做脱敏；审计日志只记录参数摘要和统计信息，不记录完整日志正文。
- 备选方案：直接调用 `docker logs`。容器 stdout 日志也可用，但应用日志文件包含更完整的业务日志且无需额外处理容器日志文件格式；Docker CLI 仍用于状态与发布工具。

### 5. Nacos 只发布查询工具

- `McpDbConfiguration` 在构造 `McpNacosRegistrar` 时过滤工具规格，只保留 `list_datasources`、`list_tables`、`describe_table`、`query` 四个数据库查询工具。
- Spring AI MCP 服务端仍从全部工具规格创建 `/mcp` 工具列表，因此 Claude Code 能看到 4 个查询工具加 5 个运维工具；Nacos 目录不包含运维工具。
- 备选方案：Nacos 也发布全部工具。会导致公开的 MCP 目录暴露运维能力，不采用。

### 6. 审计与结果返回

- 运维审计使用独立 logger `MCP_OPS_AUDIT`，记录时间、工具名、服务名、参数摘要、耗时、结果状态和拒绝/失败原因。
- `deploy_service` 返回退出码、是否超时、结果摘要和输出尾部（限制字符数），不返回完整构建日志；失败不做自动无限重试。
- 运维工具异常统一转换为包含原因的结果，避免泄露宿主机路径之外的敏感信息。

## Risks / Trade-offs

- [挂载 Docker socket 使 MCP 容器具备宿主机 root 等价权限] → 仅测试环境启用，`MCP_OPS_ENABLED` 默认关闭，只暴露固定工具和服务白名单，不提供任意命令；建议通过防火墙或访问控制限制 9290 来源，并保持强 API Key。
- [线上/其他 Nacos 客户端发现运维工具] → Nacos 注册过滤为只发布 4 个数据库查询工具；运维工具仅在直连 `/mcp` 的受信任客户端可见。
- [容器内执行 Maven 构建内存不足或耗时过长] → 提高容器内存限制、设置发布超时并返回失败摘要；如仍不稳定，后续可调整为宿主机发布代理（不在本次范围）。
- [全自动发布误操作测试机] → 本地测试通过后才触发发布；仅白名单服务；发布前校验工作区、分支和预期提交；禁止发布 `folypay-mcp-db` 自身；每次发布写入审计日志。
- [日志包含敏感信息] → 输出前脱敏明显凭证模式，限制输出规模，审计不记录完整日志正文。
- [测试机仓库未配置或路径错误] → 运维开关与路径配置缺失时返回明确错误，默认拒绝，不读取任意宿主机路径。

## Migration Plan

1. 在 `folypay-mcp-db` 实现运维配置、白名单、日志/状态/发布工具、审计与单元测试；保证关闭 `MCP_OPS_ENABLED` 时行为与现有服务一致。
2. 更新 Dockerfile、`script/docker/release.sh`、`script/docker/docker-compose.yml` 与文档：仅在运维启用时挂载 Docker socket、日志目录和代码目录，并传递 `MCP_OPS_*` 环境变量。
3. 在测试机配置环境变量并首次手动发布新版 `folypay-mcp-db`（因为自身发布保护，首次上线需人工执行一次）；确认 `/mcp` 直连显示 9 个工具、Nacos 仅显示 4 个查询工具。
4. 使用白名单服务（例如 `folypay-mall`）验证 `list_services`、`service_status`、`tail_logs`、`search_logs` 和 `deploy_service`，再验证本地修复→测试→发布→日志验证全链路。
5. 回滚策略：将 `MCP_OPS_ENABLED=false` 或恢复旧镜像并重建容器；关闭开关后不暴露运维工具，Docker socket 等挂载可移除，数据库查询工具不受影响。

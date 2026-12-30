# Tasks

## 1. 运维配置与工具暴露控制

- [x] 1.1 在 `folypay-mcp-db` 增加 `folypay.mcp.ops` 配置模型与默认值（`enabled=false`、日志根目录、代码目录、部署分支、服务白名单、超时与日志输出上限），并补充配置绑定/默认值单元测试
- [x] 1.2 为运维工具增加独立配置类与条件 Bean，仅在 `folypay.mcp.ops.enabled=true` 时创建运维工具；通过 Spring 上下文测试验证关闭时工具列表不含运维工具、开启时暴露 5 个运维工具
- [x] 1.3 修改 `McpNacosRegistrar` 的工具规格来源，仅发布 `list_datasources`、`list_tables`、`describe_table`、`query` 4 个查询工具；通过单元测试验证运维工具不会进入 Nacos 工具规格

## 2. 服务白名单、状态与日志工具

- [x] 2.1 实现服务白名单解析与服务名到日志目录/容器名的映射，拒绝未知服务、白名单外服务和 `folypay-mcp-db` 自身；补充白名单校验与自升级保护单元测试
- [x] 2.2 实现统一命令执行组件，使用参数数组调用外部命令，支持超时、进程终止与输出字符上限；补充命令成功、失败、超时和输出截断单元测试
- [x] 2.3 实现 `list_services` 与 `service_status` 工具，调用 Docker 命令获取容器名称、状态、镜像、端口、重启次数和健康状态；补充 JSON 解析、Docker 不可用错误场景单元测试
- [x] 2.4 实现 `tail_logs` 与 `search_logs` 工具，限制行数/字符数/超时，校验日志路径位于日志根目录和白名单服务目录内，支持关键字与时间范围过滤，并对明显凭证脱敏；补充截断、路径越界拒绝、关键字过滤和脱敏单元测试
- [x] 2.5 增加独立运维审计 logger（`MCP_OPS_AUDIT`）并接入全部运维工具，记录工具、服务、参数摘要、耗时和结果且不记录完整日志或凭证；补充成功/拒绝审计单元测试

## 3. 测试环境自动发布工具

- [x] 3.1 实现 `deploy_service` 前置校验：白名单、非自身服务、运维配置完整性；补充白名单外、自发布、配置缺失的拒绝单元测试
- [x] 3.2 实现发布流程：检查代码目录工作区干净与部署分支匹配，执行 `git pull --ff-only`，可选校验 `expectedCommit`，再以固定参数执行 `bash <repo>/script/docker/release.sh --services <service> --up`；使用临时仓库/假脚本测试正常发布、脏工作区拒绝、分支不匹配拒绝和预期提交不一致拒绝
- [x] 3.3 实现发布结果有界返回：退出码、超时标记、结果摘要和失败输出尾部，限制输出字符数且失败不自动重试；补充发布成功、发布脚本非零退出和超时测试
- [x] 3.4 在 `folypay-mcp-db/README.md` 补充运维工具、环境变量、安全边界和全自动排查发布流程说明，并核对文档中的命令与实际配置一致

## 4. 测试机部署集成

- [ ] 4.1 更新 `folypay-mcp-db/Dockerfile`，使运行镜像具备 Docker CLI、git、bash 等发布依赖；在测试机验证镜像可成功构建并启动现有数据库查询功能
- [ ] 4.2 更新 `script/docker/release.sh` 的 `folypay-mcp-db` 部署分支，在运维启用时传递 `MCP_OPS_*` 环境变量并挂载 Docker socket、宿主机日志目录和代码目录；通过脚本语法检查及 `--dry-run`（或测试机实际部署）确认挂载与参数正确
- [ ] 4.3 更新 `script/docker/docker-compose.yml`（及必要的运维覆盖配置）支持 `MCP_OPS_*` 环境变量、合适的内存限制和运维挂载，并补充 `script/docker/README.md` 测试机配置与安全提示；在测试机执行 `docker compose config` 验证配置解析成功

## 5. 测试机全链路验证

- [x] 5.1 运行 `folypay-mcp-db` 全部单元测试与上下文测试，确认全部通过且现有数据库查询测试无回归
- [ ] 5.2 首次手动发布新版 `folypay-mcp-db` 后，验证 `/mcp` 工具列表包含 4 个查询工具与 5 个运维工具，Nacos MCP 目录仍只显示 4 个查询工具
- [ ] 5.3 配置测试机白名单服务（如 `folypay-mall`）后，验证 `list_services`、`service_status`、`tail_logs`、`search_logs` 返回正确且有界的结果，并检查 `MCP_OPS_AUDIT` 审计日志记录完整
- [ ] 5.4 通过 `deploy_service` 发布一个白名单测试服务，验证测试机代码拉取、构建、容器重建和失败摘要行为；验证非白名单服务、脏工作区、预期提交不一致和服务自身发布均被拒绝
- [ ] 5.5 验证 Claude Code 从问题描述开始，经日志/状态查询、本地修复与测试、`deploy_service` 发布到发布后日志/状态复核的完整闭环，并确认 Nacos 工具目录未暴露运维工具

## Workflow follow-up

- 满足项目评审与验证要求后归档该变更。
- 归档前确认 `openspec validate add-mcp-db-ops-automation --strict` 通过。

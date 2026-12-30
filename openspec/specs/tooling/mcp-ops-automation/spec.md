# tooling/mcp-ops-automation Specification

## Purpose

为 Claude Code 等受信任的 MCP 客户端提供测试环境服务状态查询、应用日志排查和按白名单自动发布的能力，使测试环境问题排查、修复与发布形成受控的自动闭环。

## Requirements

### Requirement: 测试环境运维工具集

运维 MCP 服务 MUST 暴露六个工具：`list_services` 返回容器服务名称、状态、镜像与端口；`service_status` 返回指定服务运行状态与重启信息；`tail_logs` 返回指定服务最近应用日志；`search_logs` 按关键字和时间范围返回匹配日志；`restart_service` 轻量重启指定白名单服务容器，固定执行 `docker restart` 且不拉取代码或重建镜像；`deploy_service` 触发白名单服务的测试环境发布。服务 MUST NOT 暴露任意 shell 命令、任意路径或任意脚本执行工具。

#### Scenario: 列出测试服务

- **WHEN** 客户端调用 `list_services`
- **THEN** 返回测试机服务名称、运行状态、镜像和端口信息

#### Scenario: 查看服务状态

- **WHEN** 客户端调用 `service_status` 并传入服务名
- **THEN** 返回该服务的容器运行状态、重启次数与健康状态

#### Scenario: 查看最近日志

- **WHEN** 客户端调用 `tail_logs` 并传入服务名与返回行数
- **THEN** 返回该服务最近的应用日志以及是否被截断的标记

#### Scenario: 按关键字检索日志

- **WHEN** 客户端调用 `search_logs` 并传入服务名、关键字与时间范围
- **THEN** 返回匹配的日志片段以及是否被截断的标记

### Requirement: 服务白名单与自升级保护

`deploy_service` 与 `restart_service` MUST 只允许配置白名单内的服务；服务名不在白名单、不在发布脚本支持范围或为 `folypay-mcp-db` 自身时 MUST 拒绝请求并说明原因，且 MUST NOT 执行任何 git、发布或重启命令。状态与日志工具同样 MUST 拒绝未知服务。

#### Scenario: 白名单外服务被拒绝

- **WHEN** 客户端调用 `deploy_service` 传入不在白名单内的服务名
- **THEN** 返回拒绝错误且不执行 git 拉取或发布脚本

#### Scenario: 禁止通过自身工具发布自身

- **WHEN** 客户端调用 `deploy_service` 传入 `folypay-mcp-db`
- **THEN** 返回不允许自升级的错误且不执行任何发布操作

#### Scenario: 禁止通过自身工具重启自身

- **WHEN** 客户端调用 `restart_service` 传入 `folypay-mcp-db`
- **THEN** 返回不允许自重启动的错误且不执行任何重启操作

#### Scenario: 未知服务查询被拒绝

- **WHEN** 客户端调用 `service_status`、`tail_logs` 或 `search_logs` 传入不在白名单内的服务名
- **THEN** 返回拒绝错误且不读取该服务的信息或日志

### Requirement: 有界日志输出与路径隔离

日志工具 MUST 限制单次返回行数、字符数和执行超时，超出时 MUST 截断并明确标记；日志路径 MUST 限定在配置的日志根目录及白名单服务目录内，拒绝路径穿越或任意文件读取。日志中的明显凭证（如 Authorization、password、token 等）MUST 脱敏后再返回。

#### Scenario: 日志输出超限被截断

- **WHEN** 请求的日志条数或字符数超过工具上限
- **THEN** 返回上限范围内的内容并标记已截断

#### Scenario: 日志路径越界被拒绝

- **WHEN** 请求的日志路径解析后超出配置的日志根目录或白名单服务目录
- **THEN** 返回拒绝错误且不读取文件

#### Scenario: 日志凭证脱敏

- **WHEN** 返回的日志中包含 Authorization、password 或 token 值
- **THEN** 返回值中对应凭证被替换为脱敏内容

### Requirement: 测试环境全自动发布

`deploy_service` MUST 在配置的测试机代码目录校验工作区干净且当前分支匹配配置分支后执行 `git pull --ff-only`，再以固定参数执行 `script/docker/release.sh --services <service> --up`；传入预期提交时 MUST 校验拉取后的 HEAD 与预期提交一致。发布 MUST 设置超时和输出上限并返回退出码、结果摘要与失败日志尾部；发布失败 MUST NOT 自动无限重试，且 MUST 仅作用于测试环境。

#### Scenario: 白名单服务发布成功

- **WHEN** 客户端调用 `deploy_service` 传入白名单内的服务，且代码目录干净、分支匹配、预期提交校验通过
- **THEN** 执行 `git pull --ff-only` 与固定发布脚本，返回发布成功结果与退出码

#### Scenario: 工作区不干净时拒绝发布

- **WHEN** 测试机代码目录存在未提交修改
- **THEN** 返回拒绝错误且不执行 git 拉取和发布脚本

#### Scenario: 预期提交不一致时拒绝发布

- **WHEN** 传入的预期提交与 `git pull --ff-only` 后的 HEAD 不一致
- **THEN** 返回拒绝错误且不执行发布脚本

#### Scenario: 发布失败返回摘要

- **WHEN** 发布脚本执行失败或超时
- **THEN** 返回非零退出状态、失败摘要和日志尾部，且不自动无限重试

### Requirement: 运维审计

服务 MUST 为每次运维工具调用记录独立审计日志，至少包含时间、工具名、服务名、操作参数摘要、耗时、执行结果与拒绝或失败原因；审计日志 MUST NOT 记录完整日志内容、命令输出中的凭证或敏感数据。

#### Scenario: 成功调用写入审计

- **WHEN** 运维工具调用成功
- **THEN** 输出包含工具名、服务名、耗时与结果状态的审计日志

#### Scenario: 拒绝调用写入审计

- **WHEN** 运维工具因白名单、路径或发布前校验失败被拒绝
- **THEN** 输出包含工具名、服务名与拒绝原因的审计日志，且不记录完整敏感内容

### Requirement: 运维运行配置与开关

运维工具 MUST 通过配置开关启用，并配置日志根目录、测试机代码目录、部署分支和服务白名单；开关关闭时 MUST NOT 暴露运维工具，必要配置缺失或目录不可用时工具 MUST 返回明确错误且 MUST NOT 回退到宿主机任意路径。运维工具复用 MCP 端点 API Key 鉴权。

#### Scenario: 关闭运维开关不暴露运维工具

- **WHEN** 运维开关关闭时客户端列出 MCP 工具
- **THEN** 工具列表只包含数据库查询工具，不包含运维工具

#### Scenario: 必要配置缺失时返回明确错误

- **WHEN** 运维开关开启但日志根目录、代码目录或白名单未配置，客户端调用对应运维工具
- **THEN** 返回明确配置错误且不执行任何日志读取或发布操作

### Requirement: 端到端自动排查与发布闭环

在运维工具启用且测试机配置完成后，受信任的 MCP 客户端 MUST 能够通过运维工具获取测试环境故障日志与状态，结合本地代码修复和测试后调用 `deploy_service` 完成代码同步与发布，并再次通过日志和状态工具验证结果，全程无需人工登录测试机。

#### Scenario: 从报错到发布验证全自动完成

- **WHEN** 用户报告测试环境服务异常且目标服务在发布白名单内
- **THEN** 客户端可自动完成日志与状态查询、代码修复后的发布以及发布后日志和状态复核

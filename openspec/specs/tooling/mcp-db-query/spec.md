# tooling/mcp-db-query Specification

## Purpose

为开发与排障场景提供受控的数据库只读查询 MCP 服务，使 AI 客户端能够以最小权限查看测试环境业务数据结构与数据，并保证只读、脱敏、可审计且可通过 Nacos 发现。

## Requirements

### Requirement: 数据库只读查询工具集

MCP 服务 MUST 暴露四个只读工具：`list_datasources` 返回可用数据源名称与业务说明，`list_tables` 按数据源返回表名、表注释并支持关键字过滤，`describe_table` 返回指定表的字段、类型、注释与索引，`query` 在指定数据源执行只读 SQL 并返回列名与行数据。服务 MUST NOT 暴露任何写入、DDL、存储过程或事务控制工具。

#### Scenario: 列出数据源

- **WHEN** 客户端调用 `list_datasources`
- **THEN** 返回 `system`、`credit`、`risk`、`mall` 四个数据源及其业务说明

#### Scenario: 列出与过滤表

- **WHEN** 客户端调用 `list_tables` 并传入可选关键字
- **THEN** 返回对应数据源的表名与表注释，传入关键字时只返回表名或注释匹配的表

#### Scenario: 查看表结构

- **WHEN** 客户端调用 `describe_table` 传入数据源与表名
- **THEN** 返回该表的字段名、类型、可空性、注释与索引信息；表不存在时返回明确错误

#### Scenario: 执行只读查询

- **WHEN** 客户端调用 `query` 传入数据源与合法只读 SQL
- **THEN** 在对应数据源执行并返回列定义与结果行

### Requirement: 只读 SQL 约束

`query` 工具 MUST 只接受单条只读语句（`SELECT` 或以 `WITH` 开头的查询），MUST 拒绝包含写操作、DDL、多语句、`INTO OUTFILE`、`LOAD_FILE` 或管理语句的请求，拒绝时 MUST 返回明确原因且不执行任何 SQL。

#### Scenario: 允许单条 SELECT

- **WHEN** 客户端提交单条 `SELECT` 或 `WITH ... SELECT` 查询
- **THEN** 校验通过并执行

#### Scenario: 拒绝写操作与 DDL

- **WHEN** 客户端提交 `INSERT`、`UPDATE`、`DELETE`、`REPLACE`、`CREATE`、`ALTER`、`DROP`、`TRUNCATE` 等语句
- **THEN** 返回拒绝错误，数据库不产生任何变更

#### Scenario: 拒绝多语句与危险函数

- **WHEN** 客户端提交分号分隔的多条语句，或包含 `INTO OUTFILE`、`LOAD_FILE`、`SLEEP`、`BENCHMARK` 等危险调用
- **THEN** 返回拒绝错误，数据库不执行任何语句

### Requirement: 查询规模与超时保护

`query` 工具 MUST 限制单次返回行数（默认不超过 200 行，可下调但 MUST 设置硬上限）并为每次查询设置不超过 10 秒的执行超时。结果被截断时 MUST 在返回值中明确标记截断状态。`list_tables` 与 `describe_table` 的返回同样 MUST 限制规模。

#### Scenario: 超出返回行数被截断

- **WHEN** 查询结果行数超过允许上限
- **THEN** 只返回上限内的行，并在结果中标记已截断

#### Scenario: 查询超时被中止

- **WHEN** 查询执行超过超时阈值
- **THEN** 中止查询并返回超时错误，不返回部分脏结果

### Requirement: 敏感字段脱敏

`query` 与 `describe_table` 返回数据时 MUST 按列名识别敏感字段并脱敏，至少覆盖手机号、身份证号、银行卡号、密码/密钥、令牌、邮箱等类型。脱敏 MUST 在结果返回给客户端前完成，审计日志中 MUST NOT 记录未脱敏的敏感值。

#### Scenario: 手机号字段脱敏

- **WHEN** 查询结果包含列名匹配手机号的字段
- **THEN** 返回值为脱敏后的手机号格式，例如仅保留前 3 位和后 4 位

#### Scenario: 非敏感字段保持原值

- **WHEN** 查询结果只包含订单号、金额、状态等非敏感字段
- **THEN** 返回值保持数据库原始值

### Requirement: 查询审计

服务 MUST 记录每次工具调用的审计日志，至少包含时间、数据源、工具名、SQL 或表名、耗时、结果行数、执行结果（成功/拒绝/失败）；被拒绝的请求 MUST 记录拒绝原因。

#### Scenario: 成功查询写入审计

- **WHEN** `query` 工具成功执行一次查询
- **THEN** 输出一条包含数据源、SQL、耗时与行数的审计日志

#### Scenario: 拒绝请求写入审计

- **WHEN** `query` 工具因 SQL 校验失败被拒绝
- **THEN** 输出一条包含拒绝原因的审计日志，且不记录查询结果数据

### Requirement: MCP 端点鉴权

MCP 端点（`/mcp`）MUST 要求请求携带与服务端配置一致的 API Key（通过请求头传递），缺失或不匹配时 MUST 返回 401 且不处理 MCP 请求。API Key MUST 来自环境变量或外部配置，MUST NOT 硬编码在仓库文件中。

#### Scenario: 缺少或错误 API Key 被拒绝

- **WHEN** 客户端请求 `/mcp` 且未携带 API Key 或携带的值不匹配
- **THEN** 返回 401，不执行任何 MCP 工具

#### Scenario: 正确 API Key 通过

- **WHEN** 客户端请求 `/mcp` 且携带正确的 API Key
- **THEN** 正常进入 MCP 协议处理

### Requirement: Nacos MCP 自动注册

服务 MUST 在启动成功后向 Nacos MCP Registry 注册名为 `folypay-mcp-db` 的服务，协议为 Streamable HTTP，包含描述、版本、工具名称与输入 Schema 以及可访问的端点地址与端口，并注册到配置的命名空间。注册到 Nacos 的工具列表 MUST 只包含 `list_datasources`、`list_tables`、`describe_table`、`query` 四个数据库查询工具，运维自动化工具 MUST NOT 发布到 Nacos。服务 MUST 在正常停止时注销端点；注册失败 MUST 记录错误日志但 MUST NOT 阻止 MCP 服务继续提供能力。

#### Scenario: 启动注册成功

- **WHEN** 服务启动完成且 Nacos 可用
- **THEN** Nacos MCP 服务管理中出现 `folypay-mcp-db`，协议为 streamable，端点地址端口与配置一致，工具列表只包含四个数据库查询工具且不包含运维工具

#### Scenario: 正常停止注销

- **WHEN** 服务收到停止信号并正常关闭
- **THEN** 从 Nacos MCP Registry 注销该服务端点

#### Scenario: Nacos 不可用不影响启动

- **WHEN** 服务启动时 Nacos 不可达
- **THEN** 记录注册失败日志，MCP 端点仍可正常启动并响应工具调用

### Requirement: Claude Code 直连配置

仓库根目录 MUST 提供 `.mcp.json`，声明名为 `folypay-mcp-db` 的 Streamable HTTP MCP 服务并指向测试机 MCP 端点，鉴权请求头的值 MUST 通过环境变量引用而非明文写入仓库。

#### Scenario: Claude Code 发现并连接服务

- **WHEN** 开发者在设置对应环境变量后于仓库根目录启动 Claude Code
- **THEN** Claude Code 加载 `folypay-mcp-db` 服务并可调用四个只读查询工具

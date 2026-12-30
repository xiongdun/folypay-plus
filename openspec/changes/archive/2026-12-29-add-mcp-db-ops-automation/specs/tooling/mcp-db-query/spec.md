# Spec Delta

## MODIFIED Requirements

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

# Tasks

## 1. 模块骨架、配置与鉴权

- [x] 1.1 新建 `folypay-visual/folypay-mcp-db` 模块（pom、启动类、包名 `com.folypay.mcpdb`、`Dockerfile`），并注册到 `folypay-visual/pom.xml` 与 `folypay-common-bom` 无需新增依赖；执行 `mvn -pl folypay-visual/folypay-mcp-db -am -DskipTests package` 通过
- [x] 1.2 配置 `application.yml`：端口 9290、应用名 `folypay-mcp-db`、Nacos 地址/命名空间、`spring.ai.mcp.server` STREAMABLE + annotation-scanner、`folypay.mcp.*` 数据源与 API Key 配置占位（环境变量）；配置类 `McpDbProperties` 可绑定并通过单元测试
- [x] 1.3 实现 `/mcp` 路径的 `X-API-Key` 过滤器：缺失/错误返回 401 JSON，正确放行；未配置 API Key 时启动失败；编写单元测试覆盖缺失、错误、正确、未配置四种情况并通过

## 2. 数据源与只读查询工具

- [x] 2.1 按 `system / credit / risk / mall` 创建只读 `HikariDataSource` 与 `JdbcTemplate` 配置，连接参数全部来自 `folypay.mcp.db.*` 与环境变量；单元测试验证 4 个数据源 bean 的初始化属性与 defaults
- [x] 2.2 实现 `McpDbTools` 的 `list_datasources` 与 `list_tables`（`information_schema` 参数绑定查询，支持关键字过滤与结果数量限制），并编写单测验证四个数据源及关键字过滤
- [x] 2.3 实现 `describe_table`（字段、类型、可空、注释、索引；表不存在返回明确错误）并编写单测覆盖正常表与不存在表
- [x] 2.4 实现 `query` 工具：仅允许单条 `SELECT/WITH`，拒绝写操作/DDL/多语句/`FOR UPDATE`/`INTO OUTFILE`/危险函数，AST 解析使用 JSqlParser 5.4；编写守卫单测覆盖允许与各类拒绝场景
- [x] 2.5 为 `query` 增加行数上限（默认 200、硬上限 200）、截断标记、单列 4KB 截断、10 秒查询超时与超时错误处理；编写单测验证超限截断与超时
- [x] 2.6 实现按列名脱敏并复用 `SensitiveStrategy`（手机号、身份证、银行卡、密码、令牌、邮箱等），编写单测验证脱敏字段与非敏感字段原值返回
- [x] 2.7 增加工具调用审计日志（时间、数据源、工具、SQL/表名、耗时、行数、结果/拒绝原因，不记录未脱敏值），编写单测或日志断言验证成功与拒绝两类记录

## 3. Nacos MCP 注册

- [x] 3.1 实现 `McpNacosRegistrar`：使用 `nacos-client 3.3.0` 的 `NacosAiService` 在 `ApplicationReadyEvent` 注册 `folypay-mcp-db`（protocol=streamable、工具 Schema 取自 `McpServerFeatures.SyncToolSpecification`、DIRECT 端点 address/port 可配），`folypay.mcp.nacos.enabled` 可关闭；单元测试验证构造的 `McpServerBasicInfo / McpToolSpecification / McpEndpointSpec` 字段
- [x] 3.2 正常停止时注销端点并关闭 `NacosAiService`；Nacos 不可达或注册异常时只记录 error 并继续启动；单元测试模拟异常验证不抛出阻塞
- [ ] 3.3 在测试机 Nacos（3.3.0，namespace `ef5c3a33-ec64-43f9-b148-8d23d1e5f727`）验证 MCP 服务注册与注销行为（如当前环境不可达，记录为集成验证待办并说明）

## 4. 部署编排与 Claude Code 接入

- [x] 4.1 更新 `script/docker/release.sh`（服务清单、`deploy_service` 9290 端口与环境变量透传）和 `script/docker/docker-compose.yml` 增加 `folypay-mcp-db` 服务定义；`bash script/docker/release.sh --services folypay-mcp-db --dry-run` 能列出预期命令（本机仅 bash 3.2 未执行脚本，已静态核对并用等价片段验证端口与变量透传）
- [x] 4.2 在仓库根新增 `.mcp.json`，声明 `folypay-mcp-db` HTTP MCP 服务指向 `http://149.232.136.182:9290/mcp`，`X-API-Key` 使用 `${FOLYPAY_MCP_DB_TOKEN}` 环境变量展开，不包含明文密钥；检查文件内容符合 Claude Code MCP 配置格式

## 5. 集成验证

- [x] 5.1 运行 `mvn -pl folypay-visual/folypay-mcp-db -am test` 全量单测通过
- [x] 5.2 本地启动服务（关闭 Nacos 注册并使用测试库只读连接，若测试库或只读账号未就绪则使用本地临时库/H2 替代验证），curl 验证 `/mcp` 无 Key 返回 401、正确 Key 可完成 MCP 初始化并列出四个工具，调用 `list_datasources` 与 `query` 返回预期结果与脱敏效果（已使用测试库只读账号 `mcp_query_user` 本地启动实测：401/initialize/tools/list 通过，`list_datasources` 返回 4 个库，`list_tables`/`describe_table`/`query` 成功，`password` 列脱敏，写操作被拒绝，审计日志正常输出）
- [x] 5.3 核对 README 或相关文档补充 `folypay-mcp-db` 的启动环境变量、Nacos 注册与 Claude Code 接入说明（如项目 README 有对应章节）

## Workflow follow-up

- 在测试机创建只读 MySQL 账号并注入 `MCP_DB_USERNAME`、`MCP_DB_PASSWORD`、`MCP_DB_API_KEY` 后，执行实际部署并确认 Nacos 控制台可见服务与工具。

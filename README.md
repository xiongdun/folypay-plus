# FolyPay Plus

FolyPay Plus 是一套基于 Spring Cloud 的微服务业务平台，在通用后台管理能力之上，包含零售信贷、风控决策、商城与门店工作台、工作流等业务模块，配套 Vue 3 管理端 `plus-ui`。

项目当前版本为 `6.1.0`，采用 Java 21、Spring Boot 4.1.2、Spring Cloud 2025.1.4、Dubbo 3.3.6、Nacos 3.x 与 Sa-Token；后端按业务域拆分服务，数据库按域分库，服务间通过 `folypay-api` 中的 Dubbo 契约协作。

## 业务能力

| 领域 | 主要能力 |
| --- | --- |
| 系统与权限 | 用户、部门、角色、菜单、岗位、字典、参数、通知公告、客户端、操作/登录日志、在线用户、缓存监控 |
| 信贷 `credit` | 进件、信贷申请与版本化方案、客户、授信额度、合同、放款、还款计划与还款、催收、身份核验（KYC）、首付/放款/还款支付渠道与对账、回调处理 |
| 风控 `risk` | 决策引擎、策略及版本发布、变量/变量集/血缘、模型与模型验证、名单、样本标注、实验、人工复核、风险预警、决策记录与监控 |
| 商城 `mall` | 商品、分类、门店、员工、促销、横幅、C 端商城 `/app/**`、门店工作台 `/store/workbench/**`、线上线下成交流程、全款收款/退款、履约交付、分期导流、FOAL 渠道集成 |
| 工作流 `workflow` | 基于 WarmFlow 的流程定义、分类、实例、任务、事件等待、SpEL 规则，结合 LiteFlow 编排 |
| 资源 `resource` | 文件/OSS 配置与上传、短信、邮件、站内消息、统一消息推送（SSE/WebSocket）及门店证据文件 |
| 平台支撑 | 认证授权（`auth`）、网关（`gateway`）、代码生成（`gen`）、任务调度（`job`）、AI 接入（`ai`）、监控与调度控制台（`visual`） |

## 技术栈

**后端**

- Java 21、Maven 多模块、Spring Boot 4.1.2、Spring Cloud 2025.1.4、Spring Cloud Alibaba 2025.1.0.0
- Spring Cloud Gateway Server Web MVC + Jetty
- Apache Dubbo 3.3.6、Nacos 3.3.0（注册/配置中心）、Seata 2.6.0
- Sa-Token 1.46.0、MyBatis-Plus 3.5.18 + MyBatis-Plus-Join 1.5.9 + dynamic-datasource 4.6.0、HikariCP
- Redisson 4.8.0、Spring Cache、Lock4j、Hutool、MapStruct-Plus、Jackson
- WarmFlow 2.1.1、LiteFlow 2.16.3.1、SnailJob 2.0.2
- SpringDoc 3.1.1、Apache Fesod（Excel）、AWS S3 SDK、SMS4J、Spring AI 2.0.2
- 可选中间件：RocketMQ、RabbitMQ、Kafka、Elasticsearch 8.x、Logstash、SkyWalking、Prometheus/Grafana、ShardingSphere-Proxy

**前端 `plus-ui`**

- Vue 3.5 + TypeScript 6 + Vite 8 + Element Plus 2.14 + Pinia 4 + Vue Router 5
- ECharts 6、vxe-table、UnoCSS、vue-i18n、axios
- Node `^22.12.0 || ^24.0.0 || >=26.0.0`、pnpm `>=10`（`packageManager` 为 `pnpm@10.34.5`）
- 校验与测试：oxlint、oxfmt、vue-tsc、Vitest 5、Playwright 1.66（E2E 使用本机 Chrome）

## 仓库结构

```text
folypay-plus/
├── folypay-gateway/          网关，统一入口与鉴权白名单、路由转发
├── folypay-auth/             认证授权中心（登录、注册、验证码、社交登录等）
├── folypay-api/              Dubbo 服务契约（credit/mall/risk/system/workflow/resource）
├── folypay-common/           公共基础能力（core/web/mybatis/redis/satoken/security/
│                             sensitive/translation/encrypt/json/excel/oss/sms/mail/
│                             dubbo/seata/nacos/bus/log/push/liteflow/mqtt/ai/mcp 等）
├── folypay-modules/
│   ├── folypay-system/       系统管理服务
│   ├── folypay-resource/     资源、消息与文件服务
│   ├── folypay-workflow/     工作流服务
│   ├── folypay-credit/       信贷服务
│   ├── folypay-risk/         风控服务
│   ├── folypay-mall/         商城与门店服务
│   ├── folypay-gen/          代码生成服务
│   ├── folypay-job/          SnailJob 执行器与任务
│   └── folypay-ai/           SnailAI 接入服务
├── folypay-visual/           监控、调度控制台与 MCP 工具（monitor/snailjob-server/snailai-server/mcp-db）
├── folypay-example/          示例服务（demo/test-mq）
├── plus-ui/                  管理端前端（含角色自适应首页、信贷/风控/商城/工作流页面）
├── docs/                     业务与外部集成文档
├── script/                   SQL 重建脚本、Docker 编排、Nacos/Grafana 配置模板
├── openspec/                 OpenSpec 变更与规格记录
└── AGENTS.md                 仓库编码约定入口
```

## 服务与端口

各服务端口来自 `application.yml`，开发/生产 profile 通过根 `pom.xml` 的资源过滤注入。

| 服务 | 端口 | 网关路径 | 说明 |
| --- | --- | --- | --- |
| `folypay-gateway` | 9200 | - | 统一网关 |
| `folypay-auth` | 9210 | `/auth/**` | 认证授权中心 |
| `folypay-system` | 9220 | `/system/**`、`/monitor/**` | 系统管理、监控接口 |
| `folypay-mall` | 9230 | `/mall/**` | 商城、门店工作台、由 `mall.integration.*` 控制的外部渠道 |
| `folypay-credit` | 9240 | `/credit/**` | 信贷与支付 |
| `folypay-risk` | 9250 | `/risk/**` | 风控决策与模型策略 |
| `folypay-job` | 9260 | - | SnailJob 执行器 |
| `folypay-resource` | 9272 | `/resource/**` | 文件、消息、短信、邮件 |
| `folypay-workflow` | 9274 | `/workflow/**`、`/warm-flow/**`、`/warm-flow-ui/**` | 工作流 |
| `folypay-gen` | 9276 | `/tool/**` | 代码生成 |
| `folypay-ai` | 9278 | `/snail-ai/**` | AI 接入 |
| `folypay-monitor` | 9280 | - | Spring Boot Admin 监控 |
| `folypay-snailai-server` | 9282 | - | SnailAI 服务端 |
| `folypay-snailjob-server` | 9284 | - | SnailJob 调度中心 |
| `folypay-mcp-db` | 9290 | - | 只读数据库查询 MCP 服务（注册到 Nacos MCP Registry，详见 [模块说明](folypay-visual/folypay-mcp-db/README.md)） |
| `folypay-demo` / `folypay-test-mq` | 9401 / 9402 | `/demo/**`、`/test-mq/**` | 示例服务 |
| `plus-ui`（Vite dev） | 9300 | - | 管理端前端，代理 `/dev-api` 到网关 |

网关路由定义见 `script/config/nacos/folypay-gateway.yml`：除 `/warm-flow/**` 类路径外，其余业务前缀转发时均 `StripPrefix=1`。

## 快速开始

### 1. 环境准备

- JDK 21、Maven 3.9+（仓库也提供 `mvnw`）
- Node 22/24/26、pnpm 10+
- MySQL 8.4.9（或 PostgreSQL 13.6/14.2、Oracle 12c R2+）
- Nacos 3.x、Redis 8.x
- 可选：MinIO（文件存储）、Seata（分布式事务）、RocketMQ/RabbitMQ/Kafka、Elasticsearch/Logstash、SnailJob/SnailAI 控制台、监控组件

仓库中的 `application.yml`、Nacos 配置模板和 `plus-ui/.env.*` 带有开发联调地址与示例凭证，启动前请替换为你的本地或独立环境参数，切勿把真实生产凭证提交到仓库。

### 2. 初始化数据库

`script/sql/` 提供三套方言的**全量重建脚本**（会删除并重建其管理的表及数据，执行前请确认目标库并备份），每个方言四个库：

```sql
-- MySQL 8.4 示例：先创建四个 utf8mb4 库
CREATE DATABASE polypay_plus_system CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
CREATE DATABASE polypay_plus_credit CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
CREATE DATABASE polypay_plus_mall   CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
CREATE DATABASE polypay_plus_risk   CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
```

```bash
# 在 script/sql/mysql/8.4/ 下按编号执行，01 system 必须最先
mysql --default-character-set=utf8mb4 -h <host> -u <user> -p polypay_plus_system < 01_polypay_plus_system.sql
mysql --default-character-set=utf8mb4 -h <host> -u <user> -p polypay_plus_credit < 02_polypay_plus_credit.sql
mysql --default-character-set=utf8mb4 -h <host> -u <user> -p polypay_plus_mall   < 03_polypay_plus_mall.sql
mysql --default-character-set=utf8mb4 -h <host> -u <user> -p polypay_plus_risk   < 04_polypay_plus_risk.sql
```

- PostgreSQL 与 Oracle 的执行方式、类型转换与数据口径见 [script/sql/README.md](script/sql/README.md)。
- `script/sql/legacy/` 仅作历史追溯，**不要**作为初始化入口。
- `script/sql/seed/` 提供可选的商品目录与分期产品种子数据。

### 3. 启动基础中间件

`script/docker/docker-compose.yml` 汇总了 MySQL、Nacos、Redis、MinIO、Seata、消息队列、监控等中间件与 15 个后端服务的容器定义（卷挂载到 `/docker/...`，部分服务使用 `network_mode: host`，按所在环境调整）。开发时可按需启动基础设施，例如：

```bash
docker compose -f script/docker/docker-compose.yml up -d mysql nacos redis minio
```

### 4. 导入 Nacos 配置

1. 在 Nacos 创建命名空间，或在各服务 `application.yml` 中改用你的命名空间 ID。
2. 将 `script/config/nacos/` 下的配置导入 Nacos，Data ID 与文件名一致（`application-common.yml`、`datasource.yml` 及各 `folypay-*.yml`）；`seata-server.properties` 供 Seata 服务端使用。
3. 修改 `datasource.yml` 中的四个数据源（`system`、`credit`、`mall`、`risk`）、`application-common.yml` 中的 Redis/Dubbo 等公共配置，以及各业务服务的集成配置前缀。外部集成配置键与环境变量约定见 [docs/integration/configuration.md](docs/integration/configuration.md)。
4. Nacos 地址、用户名和密码在根 `pom.xml` 的 `dev`/`prod` profile 中通过 Maven 资源过滤注入（`nacos.server`、`nacos.username`、`nacos.password`）。

### 5. 启动后端

使用 IDE 时可直接运行 `.run/` 下已有的 Spring Boot 启动配置；命令行可先打包再启动：

```bash
# 打包（跳过测试）
mvn -DskipTests package

# 启动单个服务示例；按需启动 system/auth/resource/workflow/credit/risk/mall 等
java -jar folypay-gateway/target/folypay-gateway.jar
java -jar folypay-modules/folypay-credit/target/folypay-credit.jar
```

建议先启动基础服务与业务依赖服务（`system`、`auth`、`resource`、`workflow` 及相应的 `credit`/`risk`/`mall`），再启动 `gateway`。接口文档由 SpringDoc 提供，各服务运行后可访问对应 `/v3/api-docs`。

### 6. 启动前端

```bash
cd plus-ui
pnpm install
pnpm dev
```

开发服务端口来自 `plus-ui/.env.development` 的 `VITE_APP_PORT`（默认 `9300`）。`vite.config.ts` 将 `/dev-api` 代理到网关；本地联调时请把代理 `target` 改为 `http://localhost:9200`。接口加密开关 `VITE_APP_ENCRYPT` 需与后端 `api-decrypt` 配置保持一致。

## 构建与测试

```bash
# 后端全量测试；单独模块可加 -pl 与 -am
mvn test
mvn -pl folypay-modules/folypay-risk -am test -Dtest='com.folypay.risk.**.*Test' -Dsurefire.failIfNoSpecifiedTests=false

# 前端类型检查、Lint、单元测试与构建
cd plus-ui
pnpm exec vue-tsc --noEmit
pnpm lint
pnpm vitest run src
pnpm build:dev
pnpm build:prod

# 前端 Playwright E2E（默认使用本机 Chrome，自动拉起 Vite 5173）
pnpm exec playwright test e2e/dashboard.spec.ts
```

## 部署

- 一键打包并构建/推送/重建镜像：使用 `script/docker/release.sh`，默认构建 15 个后端服务镜像，具体参数、可选服务与 `.github/workflows/docker-publish.yml` 自动发布流程见 [script/docker/README.md](script/docker/README.md)。
  ```bash
  # 本地构建并重建指定服务容器
  bash script/docker/release.sh --services folypay-credit,folypay-mall --up
  ```
- 容器编排参考 `script/docker/docker-compose.yml`；前端镜像定义在 `plus-ui/Dockerfile`，Nginx 配置在 `plus-ui/nginx.conf`。

## 文档与开发约定

- [script/sql/README.md](script/sql/README.md)：数据库重建脚本与三方言执行说明
- [script/docker/README.md](script/docker/README.md)：镜像构建、推送与自动发布
- [docs/integration/configuration.md](docs/integration/configuration.md)：外部集成配置、环境变量与回调节奏约束
- [docs/mall-online-offline-purchase.md](docs/mall-online-offline-purchase.md)：商城线上线下成交流程设计
- [plus-ui/README.md](plus-ui/README.md)：前端项目说明
- [AGENTS.md](AGENTS.md) 与 `.codex/skills/folypay-plus-ai-coding/SKILL.md`：代码生成模板、分层约定、公共能力复用与自检要求
- `openspec/`：需求变更提案、规格与任务记录；可用 `openspec validate <change> --strict` 校验

## 许可证

[MIT](LICENSE)

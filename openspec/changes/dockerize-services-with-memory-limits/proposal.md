# Proposal

## Why

项目有 16 个可启动的 Spring Boot 服务，但其中 2 个（`folypay-demo`、`folypay-test-mq`）缺 Dockerfile；已有 14 个 Dockerfile 风格不一致且存在缺陷（`folypay-gateway` 引用了不存在的 `folypay-gateway-mvc.jar`）。更关键的是：所有服务容器均**未设内存上限**，配合 `network_mode: host` 且 compose 无 `mem_limit`，JVM 会按宿主机总内存估算堆，导致单服务内存占用不可控。

## What Changes

- 统一并修正 14 个现有 `Dockerfile` 的启动参数：G1 GC、`MaxRAMPercentage=70`、`InitialRAMPercentage=25`、`MetaspaceSize`/栈上限、堆转储路径、`ExitOnOutOfMemoryError`，保留 `${JAVA_OPTS}` 可覆盖。
- 修复 `folypay-gateway/Dockerfile` 的 jar 名：`folypay-gateway-mvc.jar` → `folypay-gateway.jar`。
- 统一 `credit`/`mall`/`risk` 三个被压成一行的 `ENTRYPOINT`；`maintainer` 改为 `folypay`。
- 新增 `folypay-example/folypay-demo/Dockerfile`、`folypay-example/folypay-test-mq/Dockerfile`（均 9401/9402 端口，沿用同一模板）。
- `script/docker/docker-compose.yml` 为已在 compose 中的 14 个核心服务增加 `mem_limit`（小 512m / 中 768m / 大 1024m），使 JVM 按 cgroup 限额计算堆；demo/test-mq 仅提供 Dockerfile，不入主 compose。
- **BREAKING**：
  - 服务容器被施加内存上限，实际需求超过限额的服务需调大 `mem_limit`。
  - GC 由 ZGC 改为 G1（低延迟特性变化，但小堆下更省内存），可通过 `JAVA_OPTS` 覆盖。

## Capabilities

### New Capabilities

无（部署/构建配置改动，不改变业务行为）。

### Modified Capabilities

无（无需求变化）。

> 本变更声明 `skip_specs: true`：纯部署配置改造，不产生 spec delta。

## Impact

- 文件：14 个修改的 `Dockerfile` + 2 个新增 `Dockerfile` + `script/docker/docker-compose.yml`。
- 服务：gateway/auth/system/gen/job/resource/workflow/ai/mall/credit/risk/monitor/snailai-server/snailjob-server + demo/test-mq（16 个）。
- 构建：保持现有 `ADD ./target/<artifactId>.jar` 模式，构建前仍需先 `mvn package`（不加排除 `target/` 的 `.dockerignore`）。
- 部署：`mem_limit` 影响运行时内存与 OOM 行为；需与实际负载回归确认档位。
- 不影响进行中的 `mall-storefront-mvp` 变更。

# Design

## Context

见 `proposal.md - Why`。16 个 Spring Boot 服务（Java 21 / Spring Boot 4.1.2）由各模块 `spring-boot-maven-plugin` 打成 `folypay-*.jar`（`finalName=${project.artifactId}`）。现有 14 个 Dockerfile 统一 `ADD ./target/<artifactId>.jar`，ENTRYPOINT 仅含 `-Dserver.port` / `-Djava.security.egd` / `-XX:+UseZGC` / `-XX:+HeapDumpOnOutOfMemoryError`，**无堆上限**；compose 用 `network_mode: host` 且无 `mem_limit`。`folypay-gateway` 产物已确认为 `folypay-gateway.jar`。

## Goals / Non-Goals

**Goals:**
- 16 个服务都有可构建、可运行的 Dockerfile，启动参数与各自端口/额外 gRPC 端口一致。
- 通过 G1 + `MaxRAMPercentage` + compose `mem_limit` 让 JVM 按容器限额计算堆，压缩并约束内存。
- 修复 gateway jar 名等既有缺陷，统一风格。

**Non-Goals:**
- 不改任何 Java 业务代码或 Spring 配置。
- 不改 `spring-boot-maven-plugin` / `finalName` / 镜像标签机制。
- 不引入多阶段构建（保持预构建 jar 后 `docker build`）。
- 不改 infra 服务（MySQL/Redis/Nacos 等）的 compose 定义。
- 不动进行中的 `mall-storefront-mvp`。

## Decisions

### 1. GC：G1（而非 ZGC/Serial）
- ZGC 为低延迟大堆设计，小容器（512m~1g）下元数据与线程开销偏高；Serial 最省但延迟尖峰明显。G1 在 256m~768m 堆下成熟、可预测，作为默认。
- 保留 `${JAVA_OPTS}` 位于 `-jar` 前，运维可用 `JAVA_OPTS="-XX:+UseZGC ..."` 覆盖。

### 2. 堆按 cgroup 计算
- 统一 `-XX:MaxRAMPercentage=70 -XX:InitialRAMPercentage=25`；配合 compose `mem_limit`，JVM 以限额为基准计算堆（否则在 `host` 网络无限额时按宿主内存估算，可能吃满）。
- 非堆预留 30%：`-XX:MaxMetaspaceSize=192m`（上限非预分配，防止类加载失控）、`-Xss512k`（降低每线程栈）。

### 3. 稳定性与可观测
- 保留 `-XX:+HeapDumpOnOutOfMemoryError`，加 `-XX:HeapDumpPath=/folypay/<svc>/temp`（已建 temp 目录）。
- 加 `-XX:+ExitOnOutOfMemoryError`：OOM 后退出，交由编排重启，避免僵死。

### 4. 每服务 mem_limit 分档
| 档 | mem_limit | 堆上限(70%) | 服务 |
|---|---|---|---|
| 小 | 512m | ~358m | monitor, snailjob, snailai, gen |
| 中 | 768m | ~538m | auth, system, resource, credit, risk, mall, ai |
| 大 | 1024m | ~717m | gateway, job, workflow |

- demo/test-mq 仅新增 Dockerfile、不入主 compose；若独立运行需通过 `mem_limit` 或 `JAVA_OPTS` 指定内存上限。
- 端口映射保持各自：gateway 8080；auth 9210；system 9201；gen 9202；job 9203(+29203)；resource 9204；workflow 9205；ai 9206(+29206)；mall 9207；credit 9208；risk 9209；monitor 9100；snailai 8900(+18888)；snailjob 8800(+17888)；demo 9401；test-mq 9402。

### 5. 构建上下文与 dockerignore
- 保持 `ADD ./target/<artifactId>.jar`，构建前须 `mvn package`。
- **不加**排除 `target/` 的 `.dockerignore`（会使 `ADD ./target/...` 失败）；如需忽略其它文件可另加白名单式规则。

### 6. 统一模板与修复
- 16 个 Dockerfile 采用同一 ENTRYPOINT 模板；修复 gateway `-mvc.jar` → `folypay-gateway.jar`；`credit/mall/risk` 一行式改多行；`maintainer` 改 `folypay`。
- example 服务只新增 Dockerfile；是否加入主 compose 见 Open Questions。

## Risks / Trade-offs

- [某服务实际需求超 `mem_limit` 导致容器 OOM] → 分档从保守值起步，压测后调大 `mem_limit`；`ExitOnOOM` 便于暴露。
- [G1 与原 ZGC 延迟表现差异] → 可用 `JAVA_OPTS` 覆盖，无需改镜像。
- [metaspace 192m 对超大依赖模块偏紧] → 若出现 `Metaspace` OOM，按服务上调或去掉该 cap。
- [预构建 jar 模式要求 build 前先 package] → 在 README/compose 注释说明，不引入多阶段以保持轻量。
- [webmvc gateway 与 netty 差异] → jar 名已核实，端口 8080 不变。

## Migration Plan

1. 先 `mvn -o -DskipTests package` 产出全部 jar。
2. 逐个 `docker build` 验证镜像可构建（重点验证 gateway）。
3. `docker compose up` 起依赖 + 服务，观察各容器内存与日志无 OOM/扫描异常。
4. 回归后按需微调 `mem_limit`/JVM 参数。
5. 回滚：还原 Dockerfile 与 compose 即可（无数据变更）。

## Open Questions

无（已确认 demo/test-mq 只提供 Dockerfile，不入主 compose）。

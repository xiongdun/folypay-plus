# Tasks

## 1. 基线与模板

- [x] 1.1 核对 16 个服务的 `artifactId`、jar 产物名与端口（重点确认 `folypay-gateway` 产物为 `folypay-gateway.jar`，且 `test-mq` 依赖可用）；验证：清单与 `find . -name Dockerfile` + 各模块 `spring-boot-maven-plugin` 配置一致。
- [x] 1.2 固化统一 ENTRYPOINT 模板与 `mem_limit` 分档，并对 `gateway`、`monitor` 两个样例试改；验证：两者 `docker build` 成功且镜像内 `java -version` 正常。

## 2. 修改现有 Dockerfile（14 个）

- [x] 2.1 修改 `folypay-gateway/Dockerfile`：`ADD` 的 `folypay-gateway-mvc.jar` 改为 `folypay-gateway.jar`，套用统一模板；验证：`docker build` 成功且容器内可 `java -jar app.jar --help`/启动。
- [x] 2.2 修改 `folypay-modules/*` 9 个（system/gen/job/resource/ai/mall/credit/risk/workflow）为统一模板，其中 credit/mall/risk 的一行式 `ENTRYPOINT` 改多行；验证：各模块 `docker build` 成功。
- [x] 2.3 修改 `folypay-auth` 与 `folypay-visual/*`（monitor/snailai-server/snailjob-server）为统一模板，保留各自 EXPOSE（含 17888/18888）；验证：各 `docker build` 成功。
- [x] 2.4 将 14 个 Dockerfile 的 `LABEL maintainer` 改为 `folypay`；验证：`grep -rn "maintainer" --include=Dockerfile` 全为 folypay。

## 3. 新增 example Dockerfile（2 个）

- [x] 3.1 新增 `folypay-example/folypay-demo/Dockerfile`（SERVER_PORT=9401，统一模板）；验证：`docker build` 成功并 EXPOSE 9401。
- [x] 3.2 新增 `folypay-example/folypay-test-mq/Dockerfile`（SERVER_PORT=9402，统一模板）；验证：`docker build` 成功并 EXPOSE 9402。

## 4. compose 内存限额（14 个核心服务）

- [x] 4.1 在 `script/docker/docker-compose.yml` 为 14 个已存在服务按分档加 `mem_limit`（小 512m / 中 768m / 大 1024m）；验证：`docker compose config` 解析通过，且每个服务块含对应 `mem_limit`。
- [x] 4.2 确认未新增排除 `target/` 的 `.dockerignore`（避免破坏 `ADD ./target/*.jar`）；验证：仓库无此类文件或规则。

## 5. 验证与交付

- [x] 5.1 先 `mvn -o -DskipTests package`，再对 16 个镜像逐一 `docker build`；验证：全部构建成功。
- [x] 5.2 `cd script/docker && docker compose up -d` 冒烟：验证各容器未因内存上限 OOM、端口可达、启动日志无 Bean/Mapper 扫描异常。
- [x] 5.3 输出「服务-端口-mem_limit-堆上限」对照表与可调项说明（README 或提交说明）；验证：表内 16 行齐全且与实际 Dockerfile/compose 一致。

## Workflow follow-up

- 评审与压测调参后归档该变更，并确认归档结果。

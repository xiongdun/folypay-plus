# Design

## Context

见 `proposal.md - Why`。当前 `script/docker/release.sh` 构建阶段对每个服务执行 `docker build --tag "$IMAGE"`，`--up` 阶段在 `deploy_service` 内仅 `docker container inspect "$svc"` 后 `docker rm -f "$svc"` 再 `docker run`。脚本没有在构建前记录旧镜像或按镜像反查容器，因此：

- 容器名不是 `$svc`、或存在同一镜像的已停止容器时，清理会遗漏；
- 同名 tag 被覆盖后旧镜像变成 dangling，且 `docker rmi` 按 tag 执行会失败（旧容器仍持有旧 image ID）。

## Goals / Non-Goals

**Goals:**
- `--up` 自动发现并清理使用目标服务镜像的容器（运行中与已停止），回收旧镜像，再启动新容器。
- 构建失败时旧容器保持运行；正常发布时停机窗口仅限 `stop -> run`。
- 匹配范围仅限所选服务，不误删其它服务容器；`--dry-run` 可预览清理动作。

**Non-Goals:**
- 不改 `docker-compose.yml`，不接管 compose 生命周期，不引入 compose 部署流程。
- 不清理其它服务的镜像、不使用全局 `docker system prune`。
- 不改端口、挂载、`--restart` 等现有 `docker run` 参数，不做零停机/蓝绿切换。
- 不改变 Maven 打包、镜像 tag/前缀机制。

## Decisions

### 1. 顺序：先构建新镜像，再停旧容器、rmi 旧镜像、启新容器
- 流程：`Maven 打包 -> [构建前] 记录旧镜像 ID 与容器 -> docker build -> docker push -> [--up] docker stop -> docker rm -> docker rmi 旧镜像 ID -> docker run`。
- 理由：`docker build -t 同名:tag` 不会因旧容器运行而失败，旧容器继续持有旧 image ID；构建（含耗时最长的 Maven/推送）期间服务不中断，构建失败也不会导致停服。
- 备选：先 stop/rm 容器并 rmi 旧镜像再构建。停机窗口覆盖整个构建与推送，且构建失败后服务处于无容器状态，不采用。

### 2. 构建前快照容器与旧镜像
- 每个服务构建前记录：
  - 旧镜像 ID：`docker image inspect --format '{{.Id}}' "$IMAGE"`（不存在则为空）。
  - 容器列表：`docker ps -a --format '{{.ID}}\t{{.Names}}\t{{.Image}}'`，读取全部状态容器。
- 匹配规则（满足任一即属于该服务）：
  - 容器名等于服务名（`$svc`），覆盖脚本上次 `docker run --name "$svc"` 与 compose 固定 `container_name` 的容器；
  - 容器镜像仓库 basename 等于服务名：去掉 digest（`@sha256:` 之后）、去掉最后一个 `/` 之后的 `:tag`，取最后一段路径。例如 `folypay-auth:6.1.0`、`harbor.example.com/folypay/folypay-auth:6.1.0-abc` 的 basename 都是 `folypay-auth`，兼容换 `--image-prefix` 与多 tag 并存。
- 快照必须在 `docker build` 之前完成：同名 tag 覆盖后 `ancestor=$IMAGE` 指向新 image ID，旧容器不再被该过滤条件匹配；而旧容器记录的 `.Image` 仍是旧 tag 名，构建后可能已被重新指向或变成 `<none>`，无法可靠反查。
- 不按 tag/digest 精确匹配，避免换前缀或历史 tag 遗漏；同一服务名的容器视为该服务实例，属于预期范围。

### 3. 清理动作与容错
- `docker stop -t 10 <容器ID...>`：先优雅停止，给 JVM 10 秒退出时间；随后 `docker rm <容器ID...>`。
- `docker rmi "$OLD_IMAGE_ID"`：仅在旧 ID 非空且与新镜像构建后的 ID 不同时执行；旧镜像可能被其它容器共享或标签引用，失败时打印告警并继续启动新容器，不阻断发布。
- 旧容器清理替换 `deploy_service` 里原有的按名 `docker rm -f "$svc"`，避免重复删除；若快照为空则直接 `docker run`。
- `--dry-run`：在 docker 可用时执行只读的 `docker image inspect` / `docker ps -a` 查询并打印将执行的 `stop`/`rm`/`rmi` 命令；docker 不可用或查询失败时仅打印占位说明，不终止。

### 4. 参数与输出
- `docker stop` 宽限期固定 10 秒，不新增命令行选项，保持脚本现有选项面。
- 清理动作沿用 `run` 函数输出 `+ docker ...`，与现有 `--dry-run` 风格一致；rmi 失败使用 `echo "注意: ..." >&2` 告警。

## Risks / Trade-offs

- [自动停止容器造成对应服务短暂不可用] → 仅在 `--up` 时执行，且停机窗口限制在 `stop -> run`；构建失败时不动旧容器。
- [按服务名 basename 匹配误伤其它命名空间下的同名镜像容器] → 仅对本次 `--services` 选中的服务执行，符合本地单机发布场景；如服务器同时运行多个同名镜像实例属于同一服务。
- [旧镜像 ID 被其它容器共享导致 `docker rmi` 失败] → 捕获失败并告警，继续发布，不强行加 `-f` 删除被占用的镜像。
- [旧镜像与新镜像 ID 相同（无变更重建）] → 跳过 `rmi`，避免删除正在使用的新镜像。
- [容器未退出导致 `docker rm` 失败] → `docker stop -t 10` 超时后由 Docker 强制终止，`set -e` 会立即暴露错误；不静默继续。

## Migration Plan

1. 更新 `script/docker/release.sh` 及 README/帮助文档。
2. 用 `--dry-run --services folypay-auth --up` 在服务器确认将清理的容器与镜像。
3. 在测试服务上验证：正常容器、改名容器、Exited 容器、无旧镜像、构建失败保留旧容器等场景。
4. 回滚：还原 `script/docker/release.sh` 与 `script/docker/README.md` 即可，无数据变更。

## Open Questions

无。

# Proposal

## Why

`script/docker/release.sh` 当前在 `--up` 时只按固定容器名 `$svc` 执行 `docker rm -f`，既不按镜像反查容器实例，也不清理旧镜像。如果旧版本容器被改名、由 compose 以其它名称创建、或多个容器/已停止容器（Exited）仍占用同名镜像，`docker run` 会因容器名或端口冲突失败，`docker rmi` 也会因镜像被占用失败；同时旧镜像长期以 dangling 形式残留。

## What Changes

- 在构建新镜像之前，自动发现所选服务的已有容器实例（包括 `running` 和 `exited` 状态）以及旧镜像 ID：
  - 容器名与服务名一致，或容器使用的镜像仓库名（去掉 registry/命名空间、tag、digest 后的 basename）与服务名一致。
- 保持“先构建新镜像、再停旧容器、清理旧镜像、启动新容器”的顺序：
  - `docker build` 覆盖同名 tag 时旧容器继续使用旧 image ID，构建期间服务不中断；构建失败也不影响旧容器。
  - `--up` 阶段先对发现的容器执行 `docker stop`（带宽限期）再 `docker rm`，随后在新旧 image ID 不同时执行 `docker rmi` 旧镜像（失败仅告警，不中断发布），最后 `docker run` 新容器。
- `--dry-run` 同样打印将要清理的容器与镜像命令，便于确认影响范围。
- 更新 `--help`、`README.md` 中对 `--up` 重建行为的说明。

## Capabilities

### New Capabilities

无（发布脚本工具行为调整，不改变业务能力）。

### Modified Capabilities

无（无 spec 需求变化）。

> 本变更声明 `skip_specs: true`：纯发布脚本工具改造，不产生 spec delta，与既有 `dockerize-services-with-memory-limits` 变更保持一致。

## Impact

- 文件：`script/docker/release.sh`、`script/docker/README.md`。
- 行为：`--up` 自动清理占用目标服务镜像的容器并回收旧镜像；`--dry-run` 输出增加清理步骤。
- 风险：自动 `docker stop` 会短暂中断对应服务（`stop -> run` 窗口）；容错范围为不误删非目标服务镜像的容器，rmi 失败不阻断发布。

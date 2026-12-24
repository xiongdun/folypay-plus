# Tasks

## 1. 发布脚本容器发现与清理

- [x] 1.1 在 `script/docker/release.sh` 增加构建前快照逻辑：按服务记录旧镜像 ID，并扫描 `docker ps -a` 匹配「容器名 == 服务名」或「镜像仓库 basename == 服务名」的容器 ID（含 running/exited）；验证：`bash -n script/docker/release.sh` 通过，且 `--dry-run --services folypay-auth --up` 能打印出匹配的容器与旧镜像信息。
- [x] 1.2 改造 `--up` 发布流程：构建并推送后，对快照容器执行 `docker stop -t 10`、`docker rm`，在新旧镜像 ID 不同时执行 `docker rmi 旧 ID`（失败仅告警），最后 `docker run` 新容器；移除 `deploy_service` 中按名 `docker rm -f "$svc"` 的重复逻辑；验证：`--dry-run` 输出顺序为 build -> push -> stop -> rm -> rmi -> run，且 `bash -n` 通过。

## 2. 文档与帮助

- [x] 2.1 更新 `release.sh` 的 `--up` / `--dry-run` 帮助说明及 `script/docker/README.md` 的 `--up` 章节，描述自动发现并清理旧容器、回收旧镜像及构建失败不影响旧服务的行为；验证：`bash script/docker/release.sh --help` 文案与 README 一致，文档命令可直接执行。

## 3. 场景验证

- [ ] 3.1 验证正常重建：同名 tag 下容器运行中执行 `--services folypay-auth --up`，旧容器被 stop/rm、旧镜像被 rmi、新容器启动成功；验证：`docker ps -a` 新容器为 Up，旧 image ID 不存在。
- [ ] 3.2 验证边界场景：容器改名或处于 Exited 状态时仍能被发现清理；镜像无旧版本时跳过 rmi；新旧 image ID 相同时跳过 rmi；构建阶段失败时旧容器仍在运行；验证：逐场景执行 `--skip-maven`/`--dry-run` 或模拟失败后检查 `docker ps -a` 与 `docker images` 结果符合预期。

## Workflow follow-up

- 评审与验证通过后归档该变更，并确认归档结果。

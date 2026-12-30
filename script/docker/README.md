# Docker 镜像自动构建与发布

服务器上不再需要手工 `mvn package`、逐个 `docker build`。`script/docker/release.sh` 会把这几步串起来：

1. 用项目自带的 Maven Wrapper 执行 `clean package`（默认跳过测试，与原来的手动命令一致）。
2. 按各模块的 Dockerfile 构建镜像，默认构建 `docker-compose.yml` 中的 15 个后端服务。
3. 可选 `--push` 推送到镜像仓库，可选 `--up` 自动发现并清理占用本次服务镜像的旧容器（`docker stop` / `docker rm`）、回收旧镜像（`docker rmi`），再用 `docker run -d` 重建本次涉及的服务容器（显式映射端口、挂载 `/folypay/<服务>/logs` 与 `temp`，并设置 `--restart always`）。构建在新镜像完成之后才停旧容器，因此构建失败不会影响仍在运行的旧服务。

## 快速开始

在项目根目录执行：

```bash
# Maven 打包 + 构建全部 15 个后端服务镜像
bash script/docker/release.sh

# 只发布改动过的服务，并自动重建对应容器（映射端口、挂载日志/临时目录）
bash script/docker/release.sh --services folypay-auth,folypay-mall --up

# 连同前端镜像一起构建（前端在 Dockerfile 内用 node 构建，不属于 compose 服务）
bash script/docker/release.sh --services folypay-ui

# 先不构建，看看会执行哪些命令
bash script/docker/release.sh --services folypay-auth --dry-run
```

默认本地镜像名为 `folypay-auth:6.1.0` 这类不带前缀的名称，标签取自根 `pom.xml` 的 `revision`；传入 `--image-prefix` 时才会生成 `<prefix>/folypay-auth:6.1.0`。需要执行单元测试时加 `--run-tests`；已有 `target/*.jar` 想只重建镜像时加 `--skip-maven`。

`folypay-ui` 镜像内的 Nginx 通过 `host.docker.internal` 访问宿主机已发布的网关和 SnailAI 端口。使用 `--up` 时脚本会自动添加 `host.docker.internal:host-gateway` 映射；如网关部署在其它地址，可通过 `FOLYPAY_GATEWAY_UPSTREAM`（默认 `host.docker.internal:9200`）和 `FOLYPAY_SNAILAI_UPSTREAM`（默认 `host.docker.internal:9282`）覆盖。

全部选项和可选服务名见 `bash script/docker/release.sh --help`。

`folypay-resource` 的客户影像与门店交付影像加密密钥必须由环境变量注入，长度为 16、24 或 32 位，且已写入 OSS 的影像不能随意更换密钥：

```bash
export RESOURCE_INSTALLMENT_FILE_ENCRYPT_KEY="<稳定的32位密钥>"
export RESOURCE_STORE_FILE_ENCRYPT_KEY="<稳定的32位密钥>"
bash script/docker/release.sh --services folypay-resource --up
```

`folypay-mcp-db` 的 API Key 与只读数据库账号同样通过环境变量注入（脚本只透传变量名，不打印值）：

```bash
export MCP_DB_API_KEY="<MCP 客户端访问令牌>"
export MCP_DB_USERNAME="<只读 MySQL 账号>"
export MCP_DB_PASSWORD="<只读 MySQL 密码>"
# 可选：MCP_DB_HOST、MCP_DB_PORT、MCP_DB_ADVERTISE_ADDRESS、MCP_DB_ADVERTISE_PORT、MCP_NACOS_REGISTRY_ENABLED
bash script/docker/release.sh --services folypay-mcp-db --up
```

### 启用测试环境运维工具（可选）

`folypay-mcp-db` 默认只提供数据库只读查询工具。需要在测试环境启用服务状态、日志排查和自动发布工具时，显式设置运维变量：

```bash
export MCP_OPS_ENABLED=true
export MCP_OPS_REPO_HOST_DIR="/root/folypay-plus"   # 测试机代码仓库实际目录，不要写容器内路径
export MCP_OPS_REPO_DIR="/workspace/folypay-plus"     # 容器内挂载路径，可不设置
export MCP_OPS_BRANCH="dev"
export MCP_OPS_SERVICES="folypay-mall,folypay-system"  # 服务白名单，逗号分隔
# 可选：MCP_OPS_LOG_ROOT、MCP_OPS_COMMAND_TIMEOUT_SECONDS、MCP_OPS_LOG_TIMEOUT_SECONDS、
#       MCP_OPS_LOG_MAX_LINES、MCP_OPS_LOG_MAX_CHARS、MCP_OPS_DEPLOY_TIMEOUT_SECONDS、
#       MCP_OPS_DEPLOY_OUTPUT_MAX_CHARS
bash script/docker/release.sh --services folypay-mcp-db --up
```

启用后脚本会为 `folypay-mcp-db` 容器额外挂载 `/var/run/docker.sock`、只读的 `/folypay:/host/folypay` 以及测试机代码仓库目录，并把容器内存限制调整为 2g 以支持容器内 Maven 构建。该能力等价于测试机 root 权限，仅用于测试环境，不要在生产开启；`MCP_OPS_ENABLED` 默认关闭，`folypay-mcp-db` 自身不允许通过 `deploy_service` 发布或通过 `restart_service` 重启。Nacos MCP 目录仍只显示 4 个数据库查询工具。

使用 compose 管理容器时，基础 `docker-compose.yml` 不挂载 Docker socket，请叠加运维覆盖文件：

```bash
export MCP_OPS_REPO_HOST_DIR="/root/folypay-plus"
export MCP_OPS_SERVICES="folypay-mall,folypay-system"
docker compose -f script/docker/docker-compose.yml -f script/docker/docker-compose.ops.yml up -d folypay-mcp-db
```

`release.sh` 只透传变量名，不打印密钥值；请将密钥保存在部署环境的密钥管理中，不要提交到仓库。

## 推送到镜像仓库

推送前需要先登录镜像仓库，并指定自己的镜像名前缀（即 registry 地址 + 命名空间）：

```bash
docker login harbor.example.com

FOLYPAY_IMAGE_PREFIX=harbor.example.com/folypay \
  bash script/docker/release.sh --push --tag "6.1.0-$(git rev-parse --short HEAD)"
```

也可以用环境变量在脚本里非交互登录（适合 CI）：

```bash
FOLYPAY_IMAGE_PREFIX=harbor.example.com/folypay \
REGISTRY_USERNAME=ci-user \
REGISTRY_PASSWORD="$REGISTRY_PASSWORD" \
  bash script/docker/release.sh --push
```

脚本只把 `REGISTRY_PASSWORD` 通过标准输入传给 `docker login`，不会写进脚本或打印到日志；不要把密码提交到仓库。

推送 `--push` 时建议用 `--tag` 指定不可变标签（例如 `6.1.0-<git 短哈希>`），不要反复覆盖同一个版本标签。`--image-prefix` 与 `--tag` 同样可以用环境变量 `FOLYPAY_IMAGE_PREFIX`、`FOLYPAY_IMAGE_TAG` 设置，命令行参数优先。

## 在其它服务器拉取并启动

compose 文件中 15 个后端服务的镜像已改为读取同一组环境变量，默认值保持原来的本地镜像名：

```yaml
image: ${FOLYPAY_IMAGE_PREFIX:-folypay}/folypay-auth:${FOLYPAY_IMAGE_TAG:-6.1.0}
```

所以发布服务器推送后，目标服务器设置相同的两个环境变量即可拉取并启动：

```bash
export FOLYPAY_IMAGE_PREFIX=harbor.example.com/folypay
export FOLYPAY_IMAGE_TAG=6.1.0-abc1234

docker compose -f script/docker/docker-compose.yml pull folypay-auth folypay-mall
docker compose -f script/docker/docker-compose.yml up -d --no-deps folypay-auth folypay-mall
```

在本机发布时直接加 `--up`，脚本会在构建并推送新镜像后，按服务自动发现容器名或镜像仓库名匹配的旧容器（包括运行中与已停止的实例），执行 `docker stop -t 10`、`docker rm`，在新旧镜像 ID 不同时回收旧镜像（`docker rmi`，失败仅告警不阻断发布），最后以 `docker run -d` 重建容器，自动映射端口、挂载日志/临时目录并设置 `--restart always`。加 `--dry-run` 可以先查看将执行的清理与重建命令。

## GitHub Actions 自动发布

仓库已包含 `.github/workflows/docker-publish.yml`：推送到 `dev` 或 `main` 分支时，会依次执行 Maven 打包、构建全部 15 个 compose 后端服务镜像并推送。也支持在 Actions 页面手动触发，并可填写 `services`、`tag` 或关闭推送。

- 默认镜像仓库：`ghcr.io/<仓库所属账号>/<服务名>`，镜像标签：`sha-<12 位提交哈希>`，使用 Actions 自带的 `GITHUB_TOKEN` 登录，无需额外配置。
- 需要推送到其它镜像仓库（例如 Harbor、阿里云容器镜像服务）时，在仓库 `Settings → Secrets and variables → Actions` 配置：
  - Variables：`FOLYPAY_IMAGE_PREFIX`，例如 `harbor.example.com/folypay`
  - Secrets：`REGISTRY_USERNAME`、`REGISTRY_PASSWORD`（推送仓库的用户名和密码/访问令牌）
- GHCR 上的包默认是私有的，目标服务器首次拉取前先登录：`docker login ghcr.io -u <GitHub 用户名>`（密码填 GitHub PAT，至少带 `read:packages` 权限），然后按上一节设置 `FOLYPAY_IMAGE_PREFIX=ghcr.io/<账号>` 和对应的 `FOLYPAY_IMAGE_TAG` 拉取。
- 工作流默认仍用 `-DskipTests` 打包，和原来的手动流程一致；需要跑测试时可在本地使用 `--run-tests`。如果仓库启用了分支保护或 Actions 权限限制，请确保允许工作流运行且 `GITHUB_TOKEN` 具备写 packages 的权限。

## 说明

- 可选服务：15 个后端服务，以及 `folypay-demo`、`folypay-test-mq`、`folypay-ui`；所有服务均可在 `--up` 时按预定义端口和目录启动容器。
- 默认跳过测试是沿用原先的 `mvn clean package -DskipTests`；CI 或发布前需要校验时请用 `--run-tests`。
- 工作区有未提交修改时脚本会给出提示，镜像会包含当前工作区内容；正式发布请基于干净的提交并记录镜像标签。
- 镜像构建依赖各模块的 Dockerfile 及 `target/<服务名>.jar`，沿用现有单模块构建方式。

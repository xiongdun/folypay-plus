#!/usr/bin/env bash
#
# 在安装了 Docker 的服务器上，一条命令完成 Maven 打包、镜像构建和可选发布：
#   bash script/docker/release.sh
#   bash script/docker/release.sh --push --tag "$(git rev-parse --short HEAD)"
#   bash script/docker/release.sh --services folypay-risk,folypay-mall,folypay-credit --up
# bash script/docker/release.sh --services folypay-ui,folypay-mall,folypay-credit,folypay-resource --up
# bash script/docker/release.sh --services folypay-credit --up
#bash script/docker/release.sh --services folypay-risk,folypay-mall,folypay-credit,folypay-auth,folypay-gateway,folypay-system,folypay-resource,folypay-ui --up
set -Eeuo pipefail

if (( BASH_VERSINFO[0] < 4 )); then
    echo "错误: 需要 bash 4 或更高版本。" >&2
    exit 1
fi

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd -- "$SCRIPT_DIR/../.." && pwd)"

# 服务名|构建上下文相对路径|是否纳入默认构建
SERVICE_TABLE="\
folypay-auth|folypay-auth|yes
folypay-gateway|folypay-gateway|yes
folypay-monitor|folypay-visual/folypay-monitor|yes
folypay-snailjob-server|folypay-visual/folypay-snailjob-server|yes
folypay-snailai-server|folypay-visual/folypay-snailai-server|yes
folypay-mcp-db|folypay-visual/folypay-mcp-db|yes
folypay-system|folypay-modules/folypay-system|yes
folypay-gen|folypay-modules/folypay-gen|yes
folypay-job|folypay-modules/folypay-job|yes
folypay-resource|folypay-modules/folypay-resource|yes
folypay-workflow|folypay-modules/folypay-workflow|yes
folypay-ai|folypay-modules/folypay-ai|yes
folypay-mall|folypay-modules/folypay-mall|yes
folypay-credit|folypay-modules/folypay-credit|yes
folypay-risk|folypay-modules/folypay-risk|yes
folypay-demo|folypay-example/folypay-demo|no
folypay-test-mq|folypay-example/folypay-test-mq|no
folypay-ui|plus-ui|no
"

declare -A SERVICE_DIR=()
DEFAULT_SERVICES=()
while IFS='|' read -r name rel is_default; do
    [[ -z "$name" ]] && continue
    SERVICE_DIR["$name"]="$rel"
    if [[ "$is_default" == "yes" ]]; then
        DEFAULT_SERVICES+=("$name")
    fi
done <<< "$SERVICE_TABLE"

usage() {
    cat <<'USAGE'
用法: bash script/docker/release.sh [选项]

不带 --services 时：Maven 打包整个多模块工程，并构建 15 个默认后端服务镜像。

选项:
  -s, --services LIST     只处理指定服务（逗号或空格分隔），可重复指定，例如
                          folypay-auth,folypay-mall。可选服务：
                          folypay-auth folypay-gateway folypay-monitor folypay-snailjob-server
                          folypay-snailai-server folypay-mcp-db folypay-system folypay-gen folypay-job
                          folypay-resource folypay-workflow folypay-ai folypay-mall
                          folypay-credit folypay-risk folypay-demo folypay-test-mq folypay-ui
  -t, --tag TAG           镜像标签，默认取根 pom.xml 的 revision（当前为 6.1.0）
      --image-prefix P    镜像名前缀，默认不设（本地镜像 folypay-<服务>:<tag>），
                          例如 registry.example.com/folypay
      --push              构建完成后推送镜像。可先 docker login，或设置
                          REGISTRY_USERNAME 与 REGISTRY_PASSWORD 环境变量由脚本登录
      --up                构建完成后自动发现并清理占用本次服务镜像的旧容器（stop/rm），
                          回收旧镜像（rmi），再用 docker run 重建所选容器：映射端口、
                          挂载 /folypay/<服务>/logs 与 temp、--restart always
      --skip-maven        跳过 Maven，直接用已有的 target/*.jar 构建镜像
      --run-tests         执行单元测试（默认 -DskipTests，与手动打包命令一致）
      --dry-run           只打印将要执行的命令（含 --up 时的清理步骤），不实际构建
  -h, --help              显示本帮助

环境变量:
  FOLYPAY_IMAGE_PREFIX    与 --image-prefix 相同
  FOLYPAY_IMAGE_TAG       与 --tag 相同
  REGISTRY_USERNAME / REGISTRY_PASSWORD
                          非交互推送时用于 docker login；密码只从标准输入传给 docker

示例:
  bash script/docker/release.sh
  bash script/docker/release.sh --services folypay-auth --up
  FOLYPAY_IMAGE_PREFIX=harbor.example.com/folypay \
    bash script/docker/release.sh --push --tag "$(git rev-parse --short HEAD)"
USAGE
}

die() {
    echo "错误: $*" >&2
    exit 1
}

run() {
    printf '+'
    printf ' %q' "$@"
    printf '\n'
    if (( DRY_RUN == 0 )); then
        "$@"
    fi
}

# 这些校验只允许 ASCII；显式使用 C locale，避免服务器 locale 的字符排序规则让 [A-Z] 匹配到小写字母。
is_valid_tag() {
    local LC_ALL=C
    [[ "$1" =~ ^[A-Za-z0-9_][A-Za-z0-9._-]{0,127}$ ]]
}

is_lowercase_image_prefix() {
    local LC_ALL=C
    [[ "$1" != *[A-Z]* ]]
}

# 去掉 digest/tag 与 registry/命名空间，得到镜像仓库 basename，例如
# harbor.example.com/folypay/folypay-auth:6.1.0 -> folypay-auth
image_repo_basename() {
    local ref="${1%%@*}"
    local last="${ref##*/}"
    printf '%s' "${last%%:*}"
}

declare -A OLD_IMAGE_ID=()
declare -A OLD_CONTAINER_IDS=()

snapshot_service_state() {
    local svc="$1"
    local image="$2"
    local old_id=""
    local container_ids=""

    if command -v docker >/dev/null 2>&1; then
        old_id="$(docker image inspect --format '{{.Id}}' "$image" 2>/dev/null || true)"
        local -a matched_ids=()
        local id names image_ref name
        while IFS='|' read -r id names image_ref; do
            [[ -z "$id" ]] && continue
            local matched=0
            local -a container_names=()
            IFS=',' read -r -a container_names <<< "$names"
            for name in "${container_names[@]}"; do
                if [[ "$name" == "$svc" ]]; then
                    matched=1
                    break
                fi
            done
            if (( matched == 0 )) && [[ "$(image_repo_basename "$image_ref")" == "$svc" ]]; then
                matched=1
            fi
            if (( matched == 1 )); then
                matched_ids+=("$id")
            fi
        done < <(docker ps -a --format '{{.ID}}|{{.Names}}|{{.Image}}' 2>/dev/null || true)
        if (( ${#matched_ids[@]} > 0 )); then
            container_ids="$(IFS=' '; printf '%s' "${matched_ids[*]}")"
        fi
    fi

    OLD_IMAGE_ID["$svc"]="$old_id"
    OLD_CONTAINER_IDS["$svc"]="$container_ids"
}

cleanup_service_containers() {
    local svc="$1"
    local image="$2"
    local ids_str="${OLD_CONTAINER_IDS[$svc]:-}"
    local old_id="${OLD_IMAGE_ID[$svc]:-}"
    local -a ids=()

    if [[ -n "$ids_str" ]]; then
        read -r -a ids <<< "$ids_str"
        if (( DRY_RUN == 0 )); then
            local -a existing_ids=()
            for id in "${ids[@]}"; do
                if docker container inspect "$id" >/dev/null 2>&1; then
                    existing_ids+=("$id")
                fi
            done
            if (( ${#existing_ids[@]} > 0 )); then
                ids=("${existing_ids[@]}")
            else
                ids=()
            fi
        fi
        if (( ${#ids[@]} > 0 )); then
            echo "==> 停止并移除旧容器: ${ids[*]}"
            run docker stop -t 10 "${ids[@]}"
            run docker rm "${ids[@]}"
        fi
    fi

    if [[ -z "$old_id" ]]; then
        return 0
    fi
    if (( DRY_RUN == 1 )); then
        echo "+ docker rmi $old_id  # 仅当新旧镜像 ID 不同"
        return 0
    fi
    local new_id=""
    new_id="$(docker image inspect --format '{{.Id}}' "$image" 2>/dev/null || true)"
    if [[ -n "$new_id" && "$new_id" == "$old_id" ]]; then
        echo "==> 新旧镜像 ID 相同，跳过回收旧镜像 $old_id"
        return 0
    fi
    if ! docker rmi "$old_id"; then
        echo "注意: 回收旧镜像 $old_id 失败（可能仍被其它容器引用），已跳过。" >&2
    fi
}

trap 'echo "release.sh 执行失败，请查看上面的日志（第 $LINENO 行）。" >&2' ERR

REQUESTED_SERVICES=""
TAG="${FOLYPAY_IMAGE_TAG:-}"
IMAGE_PREFIX="${FOLYPAY_IMAGE_PREFIX:-}"
DO_PUSH=0
DO_UP=0
SKIP_MAVEN=0
RUN_TESTS=0
DRY_RUN=0
SUBSET=0

while [[ $# -gt 0 ]]; do
    case "$1" in
        -s|--services)
            [[ $# -ge 2 ]] || die "$1 需要一个服务列表参数"
            REQUESTED_SERVICES+=" ${2//,/ }"
            SUBSET=1
            shift 2
            ;;
        -t|--tag)
            [[ $# -ge 2 ]] || die "$1 需要一个标签参数"
            TAG="$2"
            shift 2
            ;;
        --image-prefix)
            [[ $# -ge 2 ]] || die "$1 需要一个镜像前缀参数"
            IMAGE_PREFIX="$2"
            shift 2
            ;;
        --push)
            DO_PUSH=1
            shift
            ;;
        --up)
            DO_UP=1
            shift
            ;;
        --skip-maven)
            SKIP_MAVEN=1
            shift
            ;;
        --run-tests)
            RUN_TESTS=1
            shift
            ;;
        --dry-run)
            DRY_RUN=1
            shift
            ;;
        -h|--help)
            usage
            exit 0
            ;;
        *)
            die "未知参数: $1（使用 --help 查看帮助）"
            ;;
    esac
done

cd "$ROOT_DIR"

MAVEN_REVISION="$(awk -F'[<>]' '/<revision>/{print $3; exit}' "$ROOT_DIR/pom.xml")"
[[ -n "$MAVEN_REVISION" ]] || die "无法从 pom.xml 读取 revision"
if [[ -z "$TAG" ]]; then
    TAG="$MAVEN_REVISION"
fi

is_valid_tag "$TAG" || die "非法的镜像标签: $TAG"
IMAGE_PREFIX="${IMAGE_PREFIX%/}"
if [[ -n "$IMAGE_PREFIX" ]]; then
    [[ "$IMAGE_PREFIX" != *"://"* && "$IMAGE_PREFIX" != /* && "$IMAGE_PREFIX" != *" "* ]] || die "非法的镜像前缀: $IMAGE_PREFIX"
    is_lowercase_image_prefix "$IMAGE_PREFIX" || die "镜像前缀必须全部小写: $IMAGE_PREFIX"
fi

SELECTED=()
if [[ -n "${REQUESTED_SERVICES// /}" ]]; then
    declare -A SEEN_SERVICE=()
    for svc in $REQUESTED_SERVICES; do
        [[ -v "SERVICE_DIR[$svc]" ]] || die "未知服务: $svc（使用 --help 查看可选服务）"
        if [[ -z "${SEEN_SERVICE[$svc]:-}" ]]; then
            SELECTED+=("$svc")
            SEEN_SERVICE["$svc"]=1
        fi
    done
else
    SELECTED=("${DEFAULT_SERVICES[@]}")
fi

BUILD_MODULES=()
for svc in "${SELECTED[@]}"; do
    rel="${SERVICE_DIR[$svc]}"
    [[ "$rel" == "plus-ui" ]] && continue
    BUILD_MODULES+=("$rel")
done

SERVICE_IMAGES=()
for svc in "${SELECTED[@]}"; do
    if [[ -n "$IMAGE_PREFIX" ]]; then
        SERVICE_IMAGES+=("$IMAGE_PREFIX/$svc:$TAG")
    else
        SERVICE_IMAGES+=("$svc:$TAG")
    fi
done

if (( DRY_RUN == 0 )); then
    command -v docker >/dev/null 2>&1 || die "未找到 docker 命令"
fi

if (( DO_PUSH == 1 )) && (( DRY_RUN == 0 )); then
    if [[ -z "$IMAGE_PREFIX" ]]; then
        echo "注意: 未设置镜像前缀，将按 Docker Hub 默认命名空间推送 $TAG 镜像；建议使用 --image-prefix。" >&2
    fi
    if [[ -n "${REGISTRY_USERNAME:-}" || -n "${REGISTRY_PASSWORD:-}" ]]; then
        [[ -n "${REGISTRY_USERNAME:-}" && -n "${REGISTRY_PASSWORD:-}" ]] \
            || die "REGISTRY_USERNAME 和 REGISTRY_PASSWORD 必须同时设置"
        LOGIN_TARGET=""
        PREFIX_FIRST="${IMAGE_PREFIX%%/*}"
        if [[ "$IMAGE_PREFIX" == */* && ( "$PREFIX_FIRST" == *.* || "$PREFIX_FIRST" == *:* || "$PREFIX_FIRST" == "localhost" ) ]]; then
            LOGIN_TARGET="$PREFIX_FIRST"
        fi
        echo "==> 登录镜像仓库 ${LOGIN_TARGET:-Docker Hub}"
        printf '%s' "$REGISTRY_PASSWORD" | docker login ${LOGIN_TARGET:+"$LOGIN_TARGET"} \
            --username "$REGISTRY_USERNAME" --password-stdin
    fi
fi

if command -v git >/dev/null 2>&1 && git -C "$ROOT_DIR" rev-parse --is-inside-work-tree >/dev/null 2>&1; then
    if [[ -n "$(git -C "$ROOT_DIR" status --porcelain)" ]]; then
        echo "注意: 工作区存在未提交修改，镜像将基于当前工作区内容构建。" >&2
    fi
fi

if (( SKIP_MAVEN == 0 )); then
    if (( ${#BUILD_MODULES[@]} > 0 )); then
        MVN_CMD=(sh "$ROOT_DIR/mvnw" -B -ntp)
        if (( RUN_TESTS == 0 )); then
            MVN_CMD+=(-DskipTests)
        fi
        MVN_CMD+=(clean package)
        if (( SUBSET == 1 )); then
            MODULES_CSV="$(IFS=,; printf '%s' "${BUILD_MODULES[*]}")"
            MVN_CMD+=(-pl "$MODULES_CSV" -am)
        fi
        echo "==> Maven 打包（标签来源: $MAVEN_REVISION）"
        run "${MVN_CMD[@]}"
    else
        echo "所选服务无需 Maven 打包（folypay-ui 在 Dockerfile 内构建前端），跳过 Maven。"
    fi
else
    echo "已指定 --skip-maven，跳过 Maven 打包。"
fi

IMAGES=()
if (( DO_UP == 1 )); then
    for idx in "${!SELECTED[@]}"; do
        svc="${SELECTED[$idx]}"
        snapshot_service_state "$svc" "${SERVICE_IMAGES[$idx]}"
    done
fi

for idx in "${!SELECTED[@]}"; do
    svc="${SELECTED[$idx]}"
    rel="${SERVICE_DIR[$svc]}"
    CONTEXT_DIR="$ROOT_DIR/$rel"
    [[ -f "$CONTEXT_DIR/Dockerfile" ]] || die "找不到 Dockerfile: $rel/Dockerfile"
    if [[ "$rel" != "plus-ui" ]] && (( DRY_RUN == 0 )); then
        [[ -f "$CONTEXT_DIR/target/$svc.jar" ]] \
            || die "找不到构建产物 $rel/target/$svc.jar；请先完成 Maven 打包，或去掉 --skip-maven 重试"
    fi
    IMAGE="${SERVICE_IMAGES[$idx]}"
    echo "==> 构建镜像 $IMAGE"
    run docker build --file "$CONTEXT_DIR/Dockerfile" --tag "$IMAGE" "$CONTEXT_DIR"
    IMAGES+=("$IMAGE")
done

if (( DO_PUSH == 1 )); then
    for IMAGE in "${IMAGES[@]}"; do
        echo "==> 推送镜像 $IMAGE"
        run docker push "$IMAGE"
    done
fi

deploy_service() {
    local svc="$1"
    local image="$2"
    local -a args=(docker run -d --name "$svc")
    case "$svc" in
        folypay-gateway)
            args+=(-p 9200:9200 -e SERVER_PORT=9200
                -v /folypay/gateway/logs:/folypay/gateway/logs
                -v /folypay/gateway/temp:/folypay/gateway/temp)
            ;;
        folypay-auth)
            args+=(-p 9210:9210 -e SERVER_PORT=9210
                -v /folypay/auth/logs:/folypay/auth/logs
                -v /folypay/auth/temp:/folypay/auth/temp)
            ;;
        folypay-system)
            args+=(-p 9220:9220 -e SERVER_PORT=9220
                -v /folypay/system/logs:/folypay/system/logs
                -v /folypay/system/temp:/folypay/system/temp)
            ;;
        folypay-resource)
            args+=(-p 9272:9272 -e SERVER_PORT=9272
                -v /folypay/resource/logs:/folypay/resource/logs
                -v /folypay/resource/temp:/folypay/resource/temp)
            if [[ -n "${RESOURCE_INSTALLMENT_FILE_ENCRYPT_KEY:-}" ]]; then
                args+=(-e RESOURCE_INSTALLMENT_FILE_ENCRYPT_KEY)
            fi
            if [[ -n "${RESOURCE_STORE_FILE_ENCRYPT_KEY:-}" ]]; then
                args+=(-e RESOURCE_STORE_FILE_ENCRYPT_KEY)
            fi
            ;;
        folypay-mall)
            args+=(-p 9230:9230 -e SERVER_PORT=9230
                -v /folypay/mall/logs:/folypay/mall/logs
                -v /folypay/mall/temp:/folypay/mall/temp)
            ;;
        folypay-credit)
            args+=(-p 9240:9240 -e SERVER_PORT=9240
                -v /folypay/credit/logs:/folypay/credit/logs
                -v /folypay/credit/temp:/folypay/credit/temp)
            ;;
        folypay-risk)
            args+=(-p 9250:9250 -e SERVER_PORT=9250
                -v /folypay/risk/logs:/folypay/risk/logs
                -v /folypay/risk/temp:/folypay/risk/temp)
            ;;
        folypay-monitor)
            args+=(-p 9280:9280 -e SERVER_PORT=9280
                -v /folypay/monitor/logs:/folypay/monitor/logs
                -v /folypay/monitor/temp:/folypay/monitor/temp)
            ;;
        folypay-gen)
            args+=(-p 9276:9276 -e SERVER_PORT=9276
                -v /folypay/gen/logs:/folypay/gen/logs
                -v /folypay/gen/temp:/folypay/gen/temp)
            ;;
        folypay-job)
            args+=(-p 9260:9260 -e SERVER_PORT=9260 -e SNAIL_PORT=29203
                -v /folypay/job/logs:/folypay/job/logs
                -v /folypay/job/temp:/folypay/job/temp)
            ;;
        folypay-workflow)
            args+=(-p 9274:9274 -e SERVER_PORT=9274
                -v /folypay/workflow/logs:/folypay/workflow/logs
                -v /folypay/workflow/temp:/folypay/workflow/temp)
            ;;
        folypay-ai)
            args+=(-p 9278:9278 -p 29206:29206 -e SERVER_PORT=9278 -e SNAIL_PORT=29206
                -v /folypay/ai/logs:/folypay/ai/logs
                -v /folypay/ai/temp:/folypay/ai/temp)
            ;;
        folypay-snailjob-server)
            args+=(-p 9284:9284 -p 17888:17888 -e SERVER_PORT=9284
                -v /folypay/snailjob/logs:/folypay/snailjob/logs
                -v /folypay/snailjob/temp:/folypay/snailjob/temp)
            ;;
        folypay-snailai-server)
            args+=(-p 9282:9282 -p 18888:18888 -e SERVER_PORT=9282
                -v /folypay/snailai/logs:/folypay/snailai/logs
                -v /folypay/snailai/temp:/folypay/snailai/temp)
            ;;
        folypay-mcp-db)
            args+=(-p 9290:9290 -e SERVER_PORT=9290
                -v /folypay/mcp-db/logs:/folypay/mcp-db/logs
                -v /folypay/mcp-db/temp:/folypay/mcp-db/temp)
            for env_name in MCP_DB_API_KEY MCP_DB_USERNAME MCP_DB_PASSWORD MCP_DB_HOST MCP_DB_PORT \
                MCP_DB_ADVERTISE_ADDRESS MCP_DB_ADVERTISE_PORT MCP_NACOS_REGISTRY_ENABLED MCP_DB_ENABLED \
                MCP_OPS_ENABLED MCP_OPS_LOG_ROOT MCP_OPS_BRANCH MCP_OPS_SERVICES \
                MCP_OPS_COMMAND_TIMEOUT_SECONDS MCP_OPS_LOG_TIMEOUT_SECONDS MCP_OPS_LOG_MAX_LINES \
                MCP_OPS_LOG_MAX_CHARS MCP_OPS_DEPLOY_TIMEOUT_SECONDS MCP_OPS_DEPLOY_OUTPUT_MAX_CHARS; do
                if [[ -n "${!env_name:-}" ]]; then
                    args+=(-e "$env_name")
                fi
            done
            if [[ "${MCP_OPS_ENABLED:-false}" == "true" ]]; then
                local ops_repo_host_dir="${MCP_OPS_REPO_HOST_DIR:-}"
                local ops_repo_dir="${MCP_OPS_REPO_DIR:-/workspace/folypay-plus}"
                if [[ -z "$ops_repo_host_dir" ]]; then
                    die "MCP_OPS_ENABLED=true 时必须设置 MCP_OPS_REPO_HOST_DIR（测试机代码仓库目录）"
                fi
                if [[ ! -d "$ops_repo_host_dir" ]]; then
                    die "测试机代码仓库目录不存在: $ops_repo_host_dir"
                fi
                args+=(-e "MCP_OPS_REPO_DIR=$ops_repo_dir"
                    -v "/var/run/docker.sock:/var/run/docker.sock"
                    -v "/folypay:/host/folypay:ro"
                    -v "$ops_repo_host_dir:$ops_repo_dir")
            fi
            ;;
        folypay-demo)
            args+=(-p 9401:9401 -e SERVER_PORT=9401
                -v /folypay/demo/logs:/folypay/demo/logs
                -v /folypay/demo/temp:/folypay/demo/temp)
            ;;
        folypay-test-mq)
            args+=(-p 9402:9402 -e SERVER_PORT=9402
                -v /folypay/test-mq/logs:/folypay/test-mq/logs
                -v /folypay/test-mq/temp:/folypay/test-mq/temp)
            ;;
        folypay-ui)
            args+=(-p 9300:80 --add-host=host.docker.internal:host-gateway
                -e GATEWAY_UPSTREAM="${FOLYPAY_GATEWAY_UPSTREAM:-host.docker.internal:9200}"
                -e SNAILAI_UPSTREAM="${FOLYPAY_SNAILAI_UPSTREAM:-host.docker.internal:9282}")
            ;;
        *)
            echo "注意: 未定义 $svc 的 docker run 参数，跳过部署。" >&2
            return 0
            ;;
    esac
    args+=(--restart always "$image")
    if (( DRY_RUN == 0 )) && docker container inspect "$svc" >/dev/null 2>&1; then
        run docker rm -f "$svc"
    fi
    run "${args[@]}"
}

if (( DO_UP == 1 )); then
    for idx in "${!SELECTED[@]}"; do
        svc="${SELECTED[$idx]}"
        image="${IMAGES[$idx]}"
        echo "==> 重建容器 $svc"
        cleanup_service_containers "$svc" "$image"
        deploy_service "$svc" "$image"
    done
fi

echo
if (( DRY_RUN == 1 )); then
    echo "[dry-run] 未执行实际构建，以上为将执行的命令。"
else
    echo "完成。本次镜像："
    for IMAGE in "${IMAGES[@]}"; do
        echo "  $IMAGE"
    done
    if (( DO_PUSH == 0 && DO_UP == 0 )); then
        echo "提示: 加 --push 推送镜像，加 --up 用 docker run 重建对应容器。"
    fi
fi

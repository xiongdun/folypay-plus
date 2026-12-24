#!/usr/bin/env bash
#
# 在安装了 Docker 的服务器上，一条命令完成 Maven 打包、镜像构建和可选发布：
#   bash script/docker/release.sh
#   bash script/docker/release.sh --push --tag "$(git rev-parse --short HEAD)"
#   bash script/docker/release.sh --services folypay-auth,folypay-mall,folypay-credit --up
#
set -Eeuo pipefail

if (( BASH_VERSINFO[0] < 4 )); then
    echo "错误: 需要 bash 4 或更高版本。" >&2
    exit 1
fi

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd -- "$SCRIPT_DIR/../.." && pwd)"
COMPOSE_FILE="$SCRIPT_DIR/docker-compose.yml"

# 服务名|构建上下文相对路径|是否由 docker-compose.yml 管理|是否纳入默认构建
SERVICE_TABLE="\
folypay-auth|folypay-auth|yes|yes
folypay-gateway|folypay-gateway|yes|yes
folypay-monitor|folypay-visual/folypay-monitor|yes|yes
folypay-snailjob-server|folypay-visual/folypay-snailjob-server|yes|yes
folypay-snailai-server|folypay-visual/folypay-snailai-server|yes|yes
folypay-system|folypay-modules/folypay-system|yes|yes
folypay-gen|folypay-modules/folypay-gen|yes|yes
folypay-job|folypay-modules/folypay-job|yes|yes
folypay-resource|folypay-modules/folypay-resource|yes|yes
folypay-workflow|folypay-modules/folypay-workflow|yes|yes
folypay-ai|folypay-modules/folypay-ai|yes|yes
folypay-mall|folypay-modules/folypay-mall|yes|yes
folypay-credit|folypay-modules/folypay-credit|yes|yes
folypay-risk|folypay-modules/folypay-risk|yes|yes
folypay-demo|folypay-example/folypay-demo|no|no
folypay-test-mq|folypay-example/folypay-test-mq|no|no
folypay-ui|plus-ui|no|no
"

declare -A SERVICE_DIR=()
declare -A IS_COMPOSE_SERVICE=()
DEFAULT_SERVICES=()
while IFS='|' read -r name rel is_compose is_default; do
    [[ -z "$name" ]] && continue
    SERVICE_DIR["$name"]="$rel"
    IS_COMPOSE_SERVICE["$name"]="$is_compose"
    if [[ "$is_default" == "yes" ]]; then
        DEFAULT_SERVICES+=("$name")
    fi
done <<< "$SERVICE_TABLE"

usage() {
    cat <<'USAGE'
用法: bash script/docker/release.sh [选项]

不带 --services 时：Maven 打包整个多模块工程，并构建 14 个由 compose 管理的后端服务镜像。

选项:
  -s, --services LIST     只处理指定服务（逗号或空格分隔），可重复指定，例如
                          folypay-auth,folypay-mall。可选服务：
                          folypay-auth folypay-gateway folypay-monitor folypay-snailjob-server
                          folypay-snailai-server folypay-system folypay-gen folypay-job
                          folypay-resource folypay-workflow folypay-ai folypay-mall
                          folypay-credit folypay-risk folypay-demo folypay-test-mq folypay-ui
  -t, --tag TAG           镜像标签，默认取根 pom.xml 的 revision（当前为 6.1.0）
      --image-prefix P    镜像名前缀，默认 folypay，例如 registry.example.com/folypay
      --push              构建完成后推送镜像。可先 docker login，或设置
                          REGISTRY_USERNAME 与 REGISTRY_PASSWORD 环境变量由脚本登录
      --up                构建完成后用 docker compose 重建所选服务（仅这些服务，不动依赖）
      --skip-maven        跳过 Maven，直接用已有的 target/*.jar 构建镜像
      --run-tests         执行单元测试（默认 -DskipTests，与手动打包命令一致）
      --dry-run           只打印将要执行的命令，不实际构建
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

trap 'echo "release.sh 执行失败，请查看上面的日志（第 $LINENO 行）。" >&2' ERR

REQUESTED_SERVICES=""
TAG="${FOLYPAY_IMAGE_TAG:-}"
IMAGE_PREFIX="${FOLYPAY_IMAGE_PREFIX:-folypay}"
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
[[ -n "$IMAGE_PREFIX" ]] || die "镜像前缀不能为空"
[[ "$IMAGE_PREFIX" != *"://"* && "$IMAGE_PREFIX" != /* && "$IMAGE_PREFIX" != *" "* ]] || die "非法的镜像前缀: $IMAGE_PREFIX"
is_lowercase_image_prefix "$IMAGE_PREFIX" || die "镜像前缀必须全部小写: $IMAGE_PREFIX"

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

if (( DRY_RUN == 0 )); then
    command -v docker >/dev/null 2>&1 || die "未找到 docker 命令"
    if (( DO_UP == 1 )); then
        docker compose version >/dev/null 2>&1 || die "未找到 docker compose 插件"
    fi
fi

if (( DO_PUSH == 1 )) && (( DRY_RUN == 0 )); then
    if [[ "$IMAGE_PREFIX" == "folypay" ]]; then
        echo "注意: 仍使用默认镜像前缀 folypay（Docker Hub 的 folypay 命名空间），推送前请确认你有权限，或改用 --image-prefix。" >&2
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
for svc in "${SELECTED[@]}"; do
    rel="${SERVICE_DIR[$svc]}"
    CONTEXT_DIR="$ROOT_DIR/$rel"
    [[ -f "$CONTEXT_DIR/Dockerfile" ]] || die "找不到 Dockerfile: $rel/Dockerfile"
    if [[ "$rel" != "plus-ui" ]] && (( DRY_RUN == 0 )); then
        [[ -f "$CONTEXT_DIR/target/$svc.jar" ]] \
            || die "找不到构建产物 $rel/target/$svc.jar；请先完成 Maven 打包，或去掉 --skip-maven 重试"
    fi
    IMAGE="$IMAGE_PREFIX/$svc:$TAG"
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

if (( DO_UP == 1 )); then
    COMPOSE_SERVICES=()
    for svc in "${SELECTED[@]}"; do
        if [[ "${IS_COMPOSE_SERVICE[$svc]:-no}" == "yes" ]]; then
            COMPOSE_SERVICES+=("$svc")
        else
            echo "注意: $svc 不在 docker-compose.yml 中，跳过 compose 重建。" >&2
        fi
    done
    if (( ${#COMPOSE_SERVICES[@]} > 0 )); then
        echo "==> 用 docker compose 重建: ${COMPOSE_SERVICES[*]}"
        run env FOLYPAY_IMAGE_PREFIX="$IMAGE_PREFIX" FOLYPAY_IMAGE_TAG="$TAG" \
            docker compose -f "$COMPOSE_FILE" up -d --no-deps --force-recreate "${COMPOSE_SERVICES[@]}"
    fi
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
        echo "提示: 加 --push 推送镜像，加 --up 用 compose 重建对应服务。"
    fi
fi

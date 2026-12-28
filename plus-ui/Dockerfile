# 构建阶段
FROM node:22-alpine AS build
WORKDIR /app

# 先只复制依赖清单，利用镜像层缓存
# pnpm 10 的 overrides 和 allowBuilds 配在 pnpm-workspace.yaml，需与 lockfile 一起复制
COPY package.json pnpm-lock.yaml pnpm-workspace.yaml ./
RUN corepack enable && pnpm install --frozen-lockfile

# 复制源码并构建生产产物
COPY . .
RUN pnpm build

# 运行阶段
FROM nginx:1.31.1-alpine
# 覆盖默认站点配置：包含 /prod-api 与 /snail-ai 反向代理
ENV GATEWAY_UPSTREAM=host.docker.internal:9200 \
    SNAILAI_UPSTREAM=host.docker.internal:9282 \
    NGINX_ENVSUBST_FILTER="GATEWAY_UPSTREAM|SNAILAI_UPSTREAM"
COPY nginx.conf /etc/nginx/templates/default.conf.template
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80

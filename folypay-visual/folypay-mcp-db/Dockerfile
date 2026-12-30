# 贝尔实验室 Spring 官方推荐镜像 JDK下载地址 https://bell-sw.com/pages/downloads/
FROM docker:cli AS dockercli

FROM bellsoft/liberica-openjdk-rocky:21.0.13-cds

LABEL maintainer="folypay"

COPY --from=dockercli /usr/local/bin/docker /usr/local/bin/docker

RUN mkdir -p /folypay/mcp-db/logs /folypay/mcp-db/temp /workspace/folypay-plus \
    && if ! command -v git >/dev/null 2>&1 || ! command -v bash >/dev/null 2>&1; then \
         if command -v microdnf >/dev/null 2>&1; then \
           microdnf install -y git bash && microdnf clean all; \
         else \
           dnf install -y git bash && dnf clean all; \
         fi; \
       fi \
    && git --version && bash --version | head -1 && docker --version

WORKDIR /folypay/mcp-db

ENV SERVER_PORT=9290 LANG=C.UTF-8 LC_ALL=C.UTF-8 JAVA_OPTS=""

EXPOSE ${SERVER_PORT}

ADD ./target/folypay-mcp-db.jar ./app.jar

ENTRYPOINT exec java \
  -Djava.security.egd=file:/dev/./urandom \
  -Dserver.port=${SERVER_PORT} \
  -XX:+UseG1GC \
  -XX:MaxRAMPercentage=70 -XX:InitialRAMPercentage=25 \
  -XX:MaxMetaspaceSize=192m -Xss512k \
  -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=/folypay/mcp-db/temp \
  -XX:+ExitOnOutOfMemoryError \
  ${JAVA_OPTS} \
  -jar app.jar

# 贝尔实验室 Spring 官方推荐镜像 JDK下载地址 https://bell-sw.com/pages/downloads/
FROM bellsoft/liberica-openjdk-rocky:21.0.13-cds

LABEL maintainer="folypay"

RUN mkdir -p /folypay/snailai/logs /folypay/snailai/temp /folypay/skywalking/agent

WORKDIR /folypay/snailai

ENV SERVER_PORT=8900 LANG=C.UTF-8 LC_ALL=C.UTF-8 JAVA_OPTS=""

EXPOSE ${SERVER_PORT}
EXPOSE 18888

ADD ./target/folypay-snailai-server.jar ./app.jar

ENTRYPOINT exec java \
  -Djava.security.egd=file:/dev/./urandom \
  -Dserver.port=${SERVER_PORT} \
  -XX:+UseG1GC \
  -XX:MaxRAMPercentage=70 -XX:InitialRAMPercentage=25 \
  -XX:MaxMetaspaceSize=192m -Xss512k \
  -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=/folypay/snailai/temp \
  -XX:+ExitOnOutOfMemoryError \
  ${JAVA_OPTS} \
  -jar app.jar

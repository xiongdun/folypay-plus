# 贝尔实验室 Spring 官方推荐镜像 JDK下载地址 https://bell-sw.com/pages/downloads/
FROM bellsoft/liberica-openjdk-rocky:21.0.13-cds

LABEL maintainer="folypay"

RUN mkdir -p /folypay/gen/logs /folypay/gen/temp /folypay/skywalking/agent

WORKDIR /folypay/gen

ENV SERVER_PORT=9202 LANG=C.UTF-8 LC_ALL=C.UTF-8 JAVA_OPTS=""

EXPOSE ${SERVER_PORT}

ADD ./target/folypay-gen.jar ./app.jar

ENTRYPOINT exec java \
  -Djava.security.egd=file:/dev/./urandom \
  -Dserver.port=${SERVER_PORT} \
  -XX:+UseG1GC \
  -XX:MaxRAMPercentage=70 -XX:InitialRAMPercentage=25 \
  -XX:MaxMetaspaceSize=192m -Xss512k \
  -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=/folypay/gen/temp \
  -XX:+ExitOnOutOfMemoryError \
  ${JAVA_OPTS} \
  -jar app.jar

# 贝尔实验室 Spring 官方推荐镜像 JDK下载地址 https://bell-sw.com/pages/downloads/
FROM bellsoft/liberica-openjdk-rocky:21.0.13-cds

LABEL maintainer="folypay"

RUN mkdir -p /folypay/job/logs /folypay/job/temp /folypay/skywalking/agent

WORKDIR /folypay/job

ENV SERVER_PORT=9260 SNAIL_PORT=29203 LANG=C.UTF-8 LC_ALL=C.UTF-8 JAVA_OPTS=""

EXPOSE ${SERVER_PORT}
EXPOSE ${SNAIL_PORT}

ADD ./target/folypay-job.jar ./app.jar

ENTRYPOINT exec java \
  -Djava.security.egd=file:/dev/./urandom \
  -Dserver.port=${SERVER_PORT} \
  -XX:+UseG1GC \
  -XX:MaxRAMPercentage=70 -XX:InitialRAMPercentage=25 \
  -XX:MaxMetaspaceSize=192m -Xss512k \
  -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=/folypay/job/temp \
  -XX:+ExitOnOutOfMemoryError \
  ${JAVA_OPTS} \
  -jar app.jar

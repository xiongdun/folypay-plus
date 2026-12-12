# 贝尔实验室 Spring 官方推荐镜像 JDK下载地址 https://bell-sw.com/pages/downloads/
FROM bellsoft/liberica-openjdk-rocky:21.0.13-cds

LABEL maintainer="Lion Li"

RUN mkdir -p /folypay/mall/logs     /folypay/mall/temp     /folypay/skywalking/agent

WORKDIR /folypay/mall

ENV SERVER_PORT=9207 LANG=C.UTF-8 LC_ALL=C.UTF-8 JAVA_OPTS=""

EXPOSE ${SERVER_PORT}

ADD ./target/folypay-mall.jar ./app.jar

SHELL ["/bin/bash", "-c"]

ENTRYPOINT java -Djava.security.egd=file:/dev/./urandom -Dserver.port=${SERVER_PORT}            -XX:+HeapDumpOnOutOfMemoryError -XX:+UseZGC ${JAVA_OPTS}            -jar app.jar

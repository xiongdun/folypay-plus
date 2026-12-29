package com.folypay.mcpdb.ops;

/**
 * 测试环境服务容器状态
 *
 * @param service      服务名
 * @param found        容器是否存在
 * @param state        容器状态
 * @param running      是否运行中
 * @param health       健康状态
 * @param restartCount 重启次数
 * @param image        镜像
 * @param startedAt    启动时间
 * @author xiongdun
 * @since 2026/12/29
 */
public record ServiceStatus(String service, boolean found, String state, boolean running, String health,
                            int restartCount, String image, String startedAt) {
}

package com.folypay.mcpdb.ops;

/**
 * 测试环境服务容器信息
 *
 * @param name   服务名
 * @param status 容器状态
 * @param image  镜像
 * @param ports  端口映射
 * @author xiongdun
 * @since 2026/12/29
 */
public record ServiceInfo(String name, String status, String image, String ports) {
}

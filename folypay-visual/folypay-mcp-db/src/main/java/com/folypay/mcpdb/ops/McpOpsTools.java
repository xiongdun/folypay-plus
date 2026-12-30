package com.folypay.mcpdb.ops;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 测试环境运维 MCP 工具
 *
 * @author xiongdun
 * @since 2026/12/29
 */
@Component
@ConditionalOnProperty(prefix = "folypay.mcp.ops", name = "enabled", havingValue = "true")
public class McpOpsTools {

    private final OpsService opsService;

    /**
     * 构造运维工具
     *
     * @param opsService 运维服务
     * @author xiongdun
     * @since 2026/12/29
     */
    public McpOpsTools(OpsService opsService) {
        this.opsService = opsService;
    }

    /**
     * 列出测试环境白名单服务
     *
     * @return 服务容器信息
     * @author xiongdun
     * @since 2026/12/29
     */
    @McpTool(name = "list_services", description = "列出测试环境中已加入运维白名单的服务容器名称、运行状态、镜像和端口。")
    public List<ServiceInfo> listServices() {
        return opsService.listServices();
    }

    /**
     * 查看指定服务状态
     *
     * @param service 服务名
     * @return 服务状态
     * @author xiongdun
     * @since 2026/12/29
     */
    @McpTool(name = "service_status", description = "查询测试环境白名单服务的容器运行状态、重启次数、健康状态和镜像信息。")
    public ServiceStatus serviceStatus(
        @McpToolParam(description = "服务名，例如 folypay-mall、folypay-system、folypay-credit") String service) {
        return opsService.serviceStatus(service);
    }

    /**
     * 查看服务最近日志
     *
     * @param service 服务名
     * @param file    日志文件名，可选 console.log、error.log、info.log
     * @param lines   返回行数，可选
     * @return 日志查询结果
     * @author xiongdun
     * @since 2026/12/29
     */
    @McpTool(name = "tail_logs", description = "查看测试环境白名单服务最近的应用日志，自动限制返回行数与字符数并脱敏明显凭证。")
    public LogQueryResult tailLogs(
        @McpToolParam(description = "服务名，例如 folypay-mall") String service,
        @McpToolParam(description = "可选：日志文件名 console.log、error.log、info.log，默认 console.log", required = false)
        String file,
        @McpToolParam(description = "可选：返回最近行数，受服务端上限限制", required = false) Integer lines) {
        return opsService.tailLogs(service, file, lines);
    }

    /**
     * 按关键字检索服务日志
     *
     * @param service    服务名
     * @param keyword    关键字
     * @param minutes    最近分钟数，可选
     * @param maxMatches 最大匹配数，可选
     * @param file       日志文件名，可选
     * @return 日志查询结果
     * @author xiongdun
     * @since 2026/12/29
     */
    @McpTool(name = "search_logs", description = "在测试环境白名单服务日志中按关键字和时间范围检索匹配行，返回有界且脱敏的结果。")
    public LogQueryResult searchLogs(
        @McpToolParam(description = "服务名，例如 folypay-mall") String service,
        @McpToolParam(description = "要检索的关键字") String keyword,
        @McpToolParam(description = "可选：最近分钟数，默认 30，最大 1440", required = false) Integer minutes,
        @McpToolParam(description = "可选：最大匹配行数，默认 50，最大 200", required = false) Integer maxMatches,
        @McpToolParam(description = "可选：日志文件名 console.log、error.log、info.log；留空搜索全部存在的日志", required = false)
        String file) {
        return opsService.searchLogs(service, keyword, minutes, maxMatches, file);
    }

    /**
     * 轻量重启测试环境服务
     *
     * @param service 服务名
     * @return 重启结果
     * @author xiongdun
     * @since 2026/12/29
     */
    @McpTool(name = "restart_service", description = "轻量重启测试环境白名单服务容器：固定执行 docker restart，不拉取代码、不重建镜像；禁止重启 folypay-mcp-db 自身。")
    public RestartResult restartService(
        @McpToolParam(description = "服务名，必须位于运维白名单内，例如 folypay-risk") String service) {
        return opsService.restartService(service);
    }

    /**
     * 发布白名单服务到测试环境
     *
     * @param service        服务名
     * @param expectedCommit 预期提交，可选
     * @return 发布结果
     * @author xiongdun
     * @since 2026/12/29
     */
    @McpTool(name = "deploy_service", description = "全自动发布测试环境白名单服务：校验工作区与分支、git pull --ff-only、执行固定 release 脚本并返回结果尾部；禁止发布 folypay-mcp-db 自身。")
    public DeployResult deployService(
        @McpToolParam(description = "服务名，必须位于运维白名单内，例如 folypay-mall") String service,
        @McpToolParam(description = "可选：预期提交号（4-40 位十六进制），用于校验拉取后的 HEAD", required = false)
        String expectedCommit) {
        return opsService.deployService(service, expectedCommit);
    }
}

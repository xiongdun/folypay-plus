package com.folypay.mcpdb.config;

import com.folypay.mcpdb.ops.OpsAuditLogger;
import com.folypay.mcpdb.ops.OpsCommandRunner;
import com.folypay.mcpdb.ops.OpsDeployer;
import com.folypay.mcpdb.ops.OpsDockerClient;
import com.folypay.mcpdb.ops.OpsLogReader;
import com.folypay.mcpdb.ops.OpsService;
import com.folypay.mcpdb.ops.OpsServiceWhitelist;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MCP 运维工具配置
 *
 * @author xiongdun
 * @since 2026/12/29
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "folypay.mcp.ops", name = "enabled", havingValue = "true")
public class McpOpsConfiguration {

    /**
     * 运维审计日志
     *
     * @return 审计日志
     * @author xiongdun
     * @since 2026/12/29
     */
    @Bean
    public OpsAuditLogger opsAuditLogger() {
        return new OpsAuditLogger();
    }

    /**
     * 运维服务白名单
     *
     * @param properties 配置
     * @return 服务白名单
     * @author xiongdun
     * @since 2026/12/29
     */
    @Bean
    public OpsServiceWhitelist opsServiceWhitelist(McpDbProperties properties) {
        return new OpsServiceWhitelist(properties.getOps().getServices());
    }

    /**
     * 外部命令执行器
     *
     * @return 命令执行器
     * @author xiongdun
     * @since 2026/12/29
     */
    @Bean
    public OpsCommandRunner opsCommandRunner() {
        return new OpsCommandRunner();
    }

    /**
     * Docker 状态查询组件
     *
     * @param properties    配置
     * @param whitelist     服务白名单
     * @param commandRunner 命令执行器
     * @return Docker 状态查询组件
     * @author xiongdun
     * @since 2026/12/29
     */
    @Bean
    public OpsDockerClient opsDockerClient(McpDbProperties properties, OpsServiceWhitelist whitelist,
                                           OpsCommandRunner commandRunner) {
        return new OpsDockerClient(properties, whitelist, commandRunner);
    }

    /**
     * 日志查询组件
     *
     * @param properties 配置
     * @param whitelist  服务白名单
     * @return 日志查询组件
     * @author xiongdun
     * @since 2026/12/29
     */
    @Bean
    public OpsLogReader opsLogReader(McpDbProperties properties, OpsServiceWhitelist whitelist) {
        return new OpsLogReader(properties, whitelist);
    }

    /**
     * 自动发布组件
     *
     * @param properties    配置
     * @param whitelist     服务白名单
     * @param commandRunner 命令执行器
     * @return 发布组件
     * @author xiongdun
     * @since 2026/12/29
     */
    @Bean
    public OpsDeployer opsDeployer(McpDbProperties properties, OpsServiceWhitelist whitelist,
                                   OpsCommandRunner commandRunner) {
        return new OpsDeployer(properties, whitelist, commandRunner);
    }

    /**
     * 运维服务
     *
     * @param properties   配置
     * @param whitelist    服务白名单
     * @param dockerClient Docker 状态查询组件
     * @param logReader    日志查询组件
     * @param deployer     发布组件
     * @param auditLogger  运维审计日志
     * @return 运维服务
     * @author xiongdun
     * @since 2026/12/29
     */
    @Bean
    public OpsService opsService(McpDbProperties properties, OpsServiceWhitelist whitelist,
                                 OpsDockerClient dockerClient, OpsLogReader logReader, OpsDeployer deployer,
                                 OpsAuditLogger auditLogger) {
        return new OpsService(properties, whitelist, dockerClient, logReader, deployer, auditLogger);
    }
}

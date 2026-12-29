package com.folypay.mcpdb.ops;

import com.folypay.mcpdb.config.McpDbProperties;

import java.util.List;

/**
 * 测试环境运维服务
 *
 * @author xiongdun
 * @since 2026/12/29
 */
public class OpsService {

    private final McpDbProperties properties;
    private final OpsServiceWhitelist whitelist;
    private final OpsDockerClient dockerClient;
    private final OpsLogReader logReader;
    private final OpsDeployer deployer;
    private final OpsAuditLogger auditLogger;

    /**
     * 构造运维服务
     *
     * @param properties   配置
     * @param whitelist    服务白名单
     * @param dockerClient Docker 状态查询组件
     * @param logReader    日志查询组件
     * @param deployer     发布组件
     * @param auditLogger  运维审计日志
     * @author xiongdun
     * @since 2026/12/29
     */
    public OpsService(McpDbProperties properties, OpsServiceWhitelist whitelist, OpsDockerClient dockerClient,
                      OpsLogReader logReader, OpsDeployer deployer, OpsAuditLogger auditLogger) {
        this.properties = properties;
        this.whitelist = whitelist;
        this.dockerClient = dockerClient;
        this.logReader = logReader;
        this.deployer = deployer;
        this.auditLogger = auditLogger;
    }

    /**
     * 列出白名单服务状态
     *
     * @return 服务容器信息
     * @author xiongdun
     * @since 2026/12/29
     */
    public List<ServiceInfo> listServices() {
        long start = System.nanoTime();
        String detail = "whitelist=" + whitelist.allowedServices();
        try {
            requireOpsEnabled();
            whitelist.requireConfigured();
            List<ServiceInfo> services = dockerClient.listServices();
            auditLogger.success("list_services", "", detail, elapsedMillis(start), "count=" + services.size());
            return services;
        } catch (OpsRejectedException e) {
            auditLogger.rejected("list_services", "", detail, elapsedMillis(start), e.getMessage());
            throw e;
        } catch (RuntimeException e) {
            auditLogger.failed("list_services", "", detail, elapsedMillis(start), failureReason(e));
            throw e;
        }
    }

    /**
     * 查询指定服务状态
     *
     * @param service 服务名
     * @return 服务状态
     * @author xiongdun
     * @since 2026/12/29
     */
    public ServiceStatus serviceStatus(String service) {
        long start = System.nanoTime();
        String detail = "service=" + safe(service);
        try {
            requireOpsEnabled();
            whitelist.requireConfigured();
            String svc = whitelist.requireAllowed(service);
            ServiceStatus status = dockerClient.serviceStatus(svc);
            auditLogger.success("service_status", status.service(), detail, elapsedMillis(start),
                "found=" + status.found() + " state=" + status.state() + " restartCount=" + status.restartCount());
            return status;
        } catch (OpsRejectedException e) {
            auditLogger.rejected("service_status", safe(service), detail, elapsedMillis(start), e.getMessage());
            throw e;
        } catch (RuntimeException e) {
            auditLogger.failed("service_status", safe(service), detail, elapsedMillis(start), failureReason(e));
            throw e;
        }
    }

    /**
     * 查看最近日志
     *
     * @param service 服务名
     * @param file    日志文件名
     * @param lines   返回行数
     * @return 日志查询结果
     * @author xiongdun
     * @since 2026/12/29
     */
    public LogQueryResult tailLogs(String service, String file, Integer lines) {
        long start = System.nanoTime();
        String detail = "file=" + safe(file) + " lines=" + lines;
        try {
            requireOpsEnabled();
            whitelist.requireConfigured();
            String svc = whitelist.requireAllowed(service);
            LogQueryResult result = logReader.tailLogs(svc, file, lines);
            auditLogger.success("tail_logs", result.service(), detail, elapsedMillis(start),
                "lines=" + result.lines().size() + " truncated=" + result.truncated());
            return result;
        } catch (OpsRejectedException e) {
            auditLogger.rejected("tail_logs", safe(service), detail, elapsedMillis(start), e.getMessage());
            throw e;
        } catch (RuntimeException e) {
            auditLogger.failed("tail_logs", safe(service), detail, elapsedMillis(start), failureReason(e));
            throw e;
        }
    }

    /**
     * 按关键字检索日志
     *
     * @param service    服务名
     * @param keyword    关键字
     * @param minutes    最近分钟数
     * @param maxMatches 最大匹配数
     * @param file       日志文件名
     * @return 日志查询结果
     * @author xiongdun
     * @since 2026/12/29
     */
    public LogQueryResult searchLogs(String service, String keyword, Integer minutes, Integer maxMatches, String file) {
        long start = System.nanoTime();
        String detail = "keyword=" + safe(keyword) + " minutes=" + minutes + " maxMatches=" + maxMatches
            + " file=" + safe(file);
        try {
            requireOpsEnabled();
            whitelist.requireConfigured();
            String svc = whitelist.requireAllowed(service);
            LogQueryResult result = logReader.searchLogs(svc, keyword, minutes, maxMatches, file);
            auditLogger.success("search_logs", result.service(), detail, elapsedMillis(start),
                "matches=" + result.lines().size() + " truncated=" + result.truncated());
            return result;
        } catch (OpsRejectedException e) {
            auditLogger.rejected("search_logs", safe(service), detail, elapsedMillis(start), e.getMessage());
            throw e;
        } catch (RuntimeException e) {
            auditLogger.failed("search_logs", safe(service), detail, elapsedMillis(start), failureReason(e));
            throw e;
        }
    }

    /**
     * 轻量重启指定测试环境服务
     *
     * @param service 服务名
     * @return 重启结果
     * @author xiongdun
     * @since 2026/12/29
     */
    public RestartResult restartService(String service) {
        long start = System.nanoTime();
        String detail = "mode=docker_restart";
        try {
            requireOpsEnabled();
            whitelist.requireConfigured();
            String svc = whitelist.requireRestartAllowed(service);
            RestartResult result = dockerClient.restartService(svc);
            if (result.success()) {
                auditLogger.success("restart_service", result.service(), detail, elapsedMillis(start), result.summary());
            } else {
                auditLogger.failed("restart_service", result.service(), detail, elapsedMillis(start), result.summary());
            }
            return result;
        } catch (OpsRejectedException e) {
            auditLogger.rejected("restart_service", safe(service), detail, elapsedMillis(start), e.getMessage());
            throw e;
        } catch (RuntimeException e) {
            auditLogger.failed("restart_service", safe(service), detail, elapsedMillis(start), failureReason(e));
            throw e;
        }
    }

    /**
     * 执行测试环境服务发布
     *
     * @param service        服务名
     * @param expectedCommit 预期提交
     * @return 发布结果
     * @author xiongdun
     * @since 2026/12/29
     */
    public DeployResult deployService(String service, String expectedCommit) {
        long start = System.nanoTime();
        String detail = "expectedCommit=" + safe(expectedCommit);
        try {
            requireOpsEnabled();
            whitelist.requireConfigured();
            String svc = whitelist.requireDeployAllowed(service);
            DeployResult result = deployer.deploy(svc, expectedCommit);
            if (result.success()) {
                auditLogger.success("deploy_service", result.service(), detail, elapsedMillis(start), result.summary());
            } else {
                auditLogger.failed("deploy_service", result.service(), detail, elapsedMillis(start), result.summary());
            }
            return result;
        } catch (OpsRejectedException e) {
            auditLogger.rejected("deploy_service", safe(service), detail, elapsedMillis(start), e.getMessage());
            throw e;
        } catch (RuntimeException e) {
            auditLogger.failed("deploy_service", safe(service), detail, elapsedMillis(start), failureReason(e));
            throw e;
        }
    }

    /**
     * 校验运维开关已启用
     *
     * @author xiongdun
     * @since 2026/12/29
     */
    private void requireOpsEnabled() {
        if (!properties.getOps().isEnabled()) {
            throw new OpsRejectedException("运维工具未启用（MCP_OPS_ENABLED）");
        }
    }

    /**
     * 获取失败原因
     *
     * @param e 异常
     * @return 失败原因
     * @author xiongdun
     * @since 2026/12/29
     */
    private String failureReason(RuntimeException e) {
        return e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
    }

    /**
     * 安全处理审计参数
     *
     * @param value 原始值
     * @return 审计参数
     * @author xiongdun
     * @since 2026/12/29
     */
    private String safe(String value) {
        return value == null ? "" : value;
    }

    /**
     * 计算耗时毫秒
     *
     * @param start 开始时间纳秒
     * @return 耗时毫秒
     * @author xiongdun
     * @since 2026/12/29
     */
    private long elapsedMillis(long start) {
        return (System.nanoTime() - start) / 1_000_000L;
    }
}

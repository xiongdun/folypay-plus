package com.folypay.mcpdb.ops;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 运维服务白名单与日志目录映射
 *
 * @author xiongdun
 * @since 2026/12/29
 */
public class OpsServiceWhitelist {

    /**
     * MCP 服务自身名称
     */
    public static final String SELF_SERVICE = "folypay-mcp-db";

    private static final Map<String, String> LOG_DIRS = Map.ofEntries(
        Map.entry("folypay-auth", "auth"),
        Map.entry("folypay-gateway", "gateway"),
        Map.entry("folypay-monitor", "monitor"),
        Map.entry("folypay-snailjob-server", "snailjob"),
        Map.entry("folypay-snailai-server", "snailai"),
        Map.entry("folypay-mcp-db", "mcp-db"),
        Map.entry("folypay-system", "system"),
        Map.entry("folypay-gen", "gen"),
        Map.entry("folypay-job", "job"),
        Map.entry("folypay-resource", "resource"),
        Map.entry("folypay-workflow", "workflow"),
        Map.entry("folypay-ai", "ai"),
        Map.entry("folypay-mall", "mall"),
        Map.entry("folypay-credit", "credit"),
        Map.entry("folypay-risk", "risk"),
        Map.entry("folypay-demo", "demo"),
        Map.entry("folypay-test-mq", "test-mq"),
        Map.entry("folypay-ui", "ui"));

    private final Set<String> allowedServices;

    /**
     * 构造服务白名单
     *
     * @param services 配置的服务白名单
     * @author xiongdun
     * @since 2026/12/29
     */
    public OpsServiceWhitelist(List<String> services) {
        Set<String> sanitized = new LinkedHashSet<>();
        if (services != null) {
            for (String service : services) {
                if (service != null && !service.isBlank()) {
                    sanitized.add(service.trim());
                }
            }
        }
        this.allowedServices = Set.copyOf(sanitized);
    }

    /**
     * 获取配置的白名单服务
     *
     * @return 白名单服务列表
     * @author xiongdun
     * @since 2026/12/29
     */
    public List<String> allowedServices() {
        return allowedServices.stream().sorted().toList();
    }

    /**
     * 校验白名单已配置
     *
     * @author xiongdun
     * @since 2026/12/29
     */
    public void requireConfigured() {
        if (allowedServices.isEmpty()) {
            throw new OpsRejectedException("未配置运维服务白名单（MCP_OPS_SERVICES）");
        }
    }

    /**
     * 判断服务是否在有效白名单内
     *
     * @param service 服务名
     * @return 是否允许
     * @author xiongdun
     * @since 2026/12/29
     */
    public boolean isAllowed(String service) {
        if (service == null) {
            return false;
        }
        String trimmed = service.trim();
        return allowedServices.contains(trimmed) && LOG_DIRS.containsKey(trimmed);
    }

    /**
     * 校验服务在白名单内
     *
     * @param service 服务名
     * @return 规范化后的服务名
     * @author xiongdun
     * @since 2026/12/29
     */
    public String requireAllowed(String service) {
        if (service == null || service.isBlank()) {
            throw new OpsRejectedException("服务名不能为空");
        }
        String trimmed = service.trim();
        if (!LOG_DIRS.containsKey(trimmed)) {
            throw new OpsRejectedException("不支持的服务: " + trimmed);
        }
        if (!allowedServices.contains(trimmed)) {
            throw new OpsRejectedException("服务不在运维白名单内: " + trimmed + "，允许服务: " + allowedServices());
        }
        return trimmed;
    }

    /**
     * 校验服务允许发布，禁止发布自身
     *
     * @param service 服务名
     * @return 规范化后的服务名
     * @author xiongdun
     * @since 2026/12/29
     */
    public String requireDeployAllowed(String service) {
        String trimmed = requireAllowed(service);
        if (SELF_SERVICE.equals(trimmed)) {
            throw new OpsRejectedException("不允许通过 folypay-mcp-db 发布自身服务");
        }
        return trimmed;
    }

    /**
     * 校验服务允许重启，禁止重启自身
     *
     * @param service 服务名
     * @return 规范化后的服务名
     * @author xiongdun
     * @since 2026/12/29
     */
    public String requireRestartAllowed(String service) {
        String trimmed = requireAllowed(service);
        if (SELF_SERVICE.equals(trimmed)) {
            throw new OpsRejectedException("不允许通过 folypay-mcp-db 重启自身服务");
        }
        return trimmed;
    }

    /**
     * 获取服务日志目录短名
     *
     * @param service 服务名
     * @return 日志目录短名
     * @author xiongdun
     * @since 2026/12/29
     */
    public String logDirName(String service) {
        return LOG_DIRS.get(requireAllowed(service));
    }
}

package com.folypay.mcpdb.ops;

import com.folypay.mcpdb.config.McpDbProperties;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Docker 服务状态查询组件
 *
 * @author xiongdun
 * @since 2026/12/29
 */
public class OpsDockerClient {

    private static final int MAX_DOCKER_OUTPUT_CHARS = 200_000;

    private final McpDbProperties properties;
    private final OpsServiceWhitelist whitelist;
    private final OpsCommandRunner commandRunner;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    /**
     * 构造 Docker 状态查询组件
     *
     * @param properties    配置
     * @param whitelist     服务白名单
     * @param commandRunner 命令执行器
     * @author xiongdun
     * @since 2026/12/29
     */
    public OpsDockerClient(McpDbProperties properties, OpsServiceWhitelist whitelist, OpsCommandRunner commandRunner) {
        this.properties = properties;
        this.whitelist = whitelist;
        this.commandRunner = commandRunner;
    }

    /**
     * 列出白名单服务状态
     *
     * @return 服务容器信息
     * @author xiongdun
     * @since 2026/12/29
     */
    public List<ServiceInfo> listServices() {
        whitelist.requireConfigured();
        CommandResult result = runDocker(List.of("docker", "ps", "-a", "--format", "{{json .}}"));
        if (result.timedOut()) {
            throw new OpsExecutionException("Docker 服务列表查询超时");
        }
        if (result.exitCode() != 0) {
            throw new OpsExecutionException("Docker 服务列表查询失败: " + abbreviate(result.output()));
        }
        Map<String, ServiceInfo> found = new LinkedHashMap<>();
        for (String line : result.output().lines().toList()) {
            if (line.isBlank()) {
                continue;
            }
            try {
                JsonNode node = jsonMapper.readTree(line);
                String name = node.path("Names").asString("").trim();
                if (whitelist.isAllowed(name)) {
                    found.put(name, new ServiceInfo(name, node.path("State").asString(""),
                        node.path("Image").asString(""), node.path("Ports").asString("")));
                }
            } catch (Exception e) {
                throw new OpsExecutionException("解析 Docker 服务列表失败: " + e.getMessage(), e);
            }
        }
        List<ServiceInfo> services = new ArrayList<>();
        for (String allowed : whitelist.allowedServices()) {
            if (!whitelist.isAllowed(allowed)) {
                continue;
            }
            ServiceInfo info = found.get(allowed);
            services.add(info != null ? info : new ServiceInfo(allowed, "not_found", "", ""));
        }
        return services;
    }

    /**
     * 查询指定服务容器状态
     *
     * @param service 服务名
     * @return 服务状态
     * @author xiongdun
     * @since 2026/12/29
     */
    public ServiceStatus serviceStatus(String service) {
        String svc = whitelist.requireAllowed(service);
        CommandResult result = runDocker(List.of("docker", "inspect", svc));
        if (result.timedOut()) {
            throw new OpsExecutionException("Docker 服务状态查询超时");
        }
        if (result.exitCode() != 0) {
            String lower = result.output().toLowerCase(Locale.ROOT);
            if (lower.contains("no such") || lower.contains("not found")) {
                return new ServiceStatus(svc, false, "not_found", false, "", 0, "", "");
            }
            throw new OpsExecutionException("Docker 服务状态查询失败: " + abbreviate(result.output()));
        }
        try {
            JsonNode root = jsonMapper.readTree(result.output());
            JsonNode node = root != null && root.isArray() ? root.get(0) : root;
            if (node == null || node.isNull()) {
                throw new OpsExecutionException("Docker 服务状态返回为空");
            }
            JsonNode state = node.path("State");
            return new ServiceStatus(
                svc,
                true,
                state.path("Status").asString(""),
                state.path("Running").asBoolean(false),
                state.path("Health").path("Status").asString(""),
                node.path("RestartCount").asInt(0),
                node.path("Config").path("Image").asString(""),
                state.path("StartedAt").asString(""));
        } catch (OpsExecutionException e) {
            throw e;
        } catch (Exception e) {
            throw new OpsExecutionException("解析 Docker 服务状态失败: " + e.getMessage(), e);
        }
    }

    /**
     * 重启指定白名单服务容器
     *
     * @param service 服务名
     * @return 重启结果
     * @author xiongdun
     * @since 2026/12/29
     */
    public RestartResult restartService(String service) {
        String svc = whitelist.requireRestartAllowed(service);
        long start = System.nanoTime();
        CommandResult result = runDocker(List.of("docker", "restart", svc));
        boolean success = result.success();
        String summary;
        if (success) {
            summary = "重启成功";
        } else if (result.timedOut()) {
            summary = "重启超时";
        } else {
            summary = "重启失败（退出码 " + result.exitCode() + "）";
        }
        return new RestartResult(svc, success, result.exitCode(), result.timedOut(), summary,
            abbreviate(result.output()), elapsedMillis(start));
    }

    /**
     * 执行 Docker 命令
     *
     * @param command 命令
     * @return 执行结果
     * @author xiongdun
     * @since 2026/12/29
     */
    private CommandResult runDocker(List<String> command) {
        int timeoutSeconds = Math.max(1, Math.min(properties.getOps().getCommandTimeoutSeconds(), 120));
        try {
            return commandRunner.run(command, timeoutSeconds, MAX_DOCKER_OUTPUT_CHARS);
        } catch (OpsExecutionException e) {
            throw new OpsExecutionException("Docker 命令执行失败: " + e.getMessage(), e);
        }
    }

    /**
     * 截取错误输出摘要
     *
     * @param output 输出
     * @return 摘要
     * @author xiongdun
     * @since 2026/12/29
     */
    private String abbreviate(String output) {
        if (output == null) {
            return "";
        }
        String trimmed = output.trim();
        return trimmed.length() <= 500 ? trimmed : trimmed.substring(0, 500) + "...[truncated]";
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

package com.folypay.mcpdb.ops;

import com.folypay.mcpdb.config.McpDbProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * OpsDockerClient 单元测试
 *
 * @author xiongdun
 * @since 2026/12/29
 */
@DisplayName("Docker 运维状态查询")
class OpsDockerClientTest {

    private McpDbProperties properties;
    private OpsServiceWhitelist whitelist;
    private OpsCommandRunner commandRunner;
    private OpsDockerClient dockerClient;

    @BeforeEach
    void setUp() {
        properties = new McpDbProperties();
        properties.getOps().setEnabled(true);
        whitelist = new OpsServiceWhitelist(List.of("folypay-mall", "folypay-system"));
        commandRunner = mock(OpsCommandRunner.class);
        dockerClient = new OpsDockerClient(properties, whitelist, commandRunner);
    }

    @Test
    @DisplayName("解析 docker ps JSON 并补齐未找到的白名单服务")
    void shouldParseDockerPsOutput() {
        String output = """
            {"Names":"folypay-mall","State":"running","Status":"Up 2 hours","Image":"folypay/folypay-mall:6.1.0","Ports":"0.0.0.0:9230->9230/tcp"}
            {"Names":"other-service","State":"running","Image":"other:1","Ports":""}
            """;
        when(commandRunner.run(anyList(), anyInt(), anyInt()))
            .thenReturn(new CommandResult(0, false, output, false, 3L));

        List<ServiceInfo> services = dockerClient.listServices();

        assertEquals(2, services.size());
        ServiceInfo mall = services.stream().filter(s -> s.name().equals("folypay-mall")).findFirst().orElseThrow();
        assertEquals("running", mall.status());
        assertEquals("folypay/folypay-mall:6.1.0", mall.image());
        assertEquals("0.0.0.0:9230->9230/tcp", mall.ports());
        ServiceInfo system = services.stream().filter(s -> s.name().equals("folypay-system")).findFirst().orElseThrow();
        assertEquals("not_found", system.status());
    }

    @Test
    @DisplayName("解析 docker inspect 状态、健康与重启次数")
    void shouldParseDockerInspectOutput() {
        String output = """
            [{
              "RestartCount": 2,
              "Config": {"Image": "folypay/folypay-mall:6.1.0"},
              "State": {"Status": "running", "Running": true, "StartedAt": "2026-12-29T01:00:00Z",
                "Health": {"Status": "healthy"}}
            }]
            """;
        when(commandRunner.run(anyList(), anyInt(), anyInt()))
            .thenReturn(new CommandResult(0, false, output, false, 4L));

        ServiceStatus status = dockerClient.serviceStatus("folypay-mall");

        assertTrue(status.found());
        assertEquals("running", status.state());
        assertTrue(status.running());
        assertEquals("healthy", status.health());
        assertEquals(2, status.restartCount());
        assertEquals("folypay/folypay-mall:6.1.0", status.image());
        assertEquals("2026-12-29T01:00:00Z", status.startedAt());
    }

    @Test
    @DisplayName("容器不存在时返回 not_found")
    void shouldReturnNotFoundWhenContainerMissing() {
        when(commandRunner.run(anyList(), anyInt(), anyInt()))
            .thenReturn(new CommandResult(1, false, "Error: No such object: folypay-mall", false, 2L));

        ServiceStatus status = dockerClient.serviceStatus("folypay-mall");

        assertFalse(status.found());
        assertEquals("not_found", status.state());
    }

    @Test
    @DisplayName("Docker 不可用或执行失败时返回明确错误")
    void shouldFailWhenDockerUnavailable() {
        when(commandRunner.run(anyList(), anyInt(), anyInt()))
            .thenThrow(new OpsExecutionException("命令启动失败: docker: not found"));

        OpsExecutionException ex = assertThrows(OpsExecutionException.class, () -> dockerClient.listServices());

        assertTrue(ex.getMessage().contains("Docker 命令执行失败"));
    }

    @Test
    @DisplayName("Docker 命令非零退出时返回执行失败")
    void shouldFailWhenDockerReturnsNonZero() {
        when(commandRunner.run(anyList(), anyInt(), anyInt()))
            .thenReturn(new CommandResult(1, false, "Cannot connect to the Docker daemon", false, 2L));

        OpsExecutionException ex = assertThrows(OpsExecutionException.class,
            () -> dockerClient.serviceStatus("folypay-mall"));

        assertTrue(ex.getMessage().contains("Docker 服务状态查询失败"));
    }

    @Test
    @DisplayName("重启白名单服务时固定执行 docker restart")
    void shouldRestartWhitelistedService() {
        when(commandRunner.run(eq(List.of("docker", "restart", "folypay-mall")), anyInt(), anyInt()))
            .thenReturn(new CommandResult(0, false, "folypay-mall\n", false, 5L));

        RestartResult result = dockerClient.restartService("folypay-mall");

        assertTrue(result.success());
        assertEquals("重启成功", result.summary());
        assertEquals("folypay-mall", result.output());
        verify(commandRunner).run(eq(List.of("docker", "restart", "folypay-mall")), anyInt(), anyInt());
    }

    @Test
    @DisplayName("重启命令失败时返回失败摘要")
    void shouldReturnFailureWhenRestartFails() {
        when(commandRunner.run(eq(List.of("docker", "restart", "folypay-mall")), anyInt(), anyInt()))
            .thenReturn(new CommandResult(1, false, "Cannot restart container folypay-mall", false, 5L));

        RestartResult result = dockerClient.restartService("folypay-mall");

        assertFalse(result.success());
        assertEquals("重启失败（退出码 1）", result.summary());
        assertTrue(result.output().contains("Cannot restart container"));
    }
}

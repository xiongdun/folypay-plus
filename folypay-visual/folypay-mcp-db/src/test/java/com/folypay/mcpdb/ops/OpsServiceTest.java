package com.folypay.mcpdb.ops;

import com.folypay.mcpdb.config.McpDbProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * OpsService 单元测试
 *
 * @author xiongdun
 * @since 2026/12/29
 */
@DisplayName("运维服务编排与审计")
class OpsServiceTest {

    private McpDbProperties properties;
    private OpsServiceWhitelist whitelist;
    private OpsDockerClient dockerClient;
    private OpsLogReader logReader;
    private OpsDeployer deployer;
    private OpsAuditLogger auditLogger;
    private OpsService opsService;

    @BeforeEach
    void setUp() {
        properties = new McpDbProperties();
        properties.getOps().setEnabled(true);
        whitelist = new OpsServiceWhitelist(List.of("folypay-mall"));
        dockerClient = mock(OpsDockerClient.class);
        logReader = mock(OpsLogReader.class);
        deployer = mock(OpsDeployer.class);
        auditLogger = mock(OpsAuditLogger.class);
        opsService = new OpsService(properties, whitelist, dockerClient, logReader, deployer, auditLogger);
    }

    @Test
    @DisplayName("成功列出服务写入成功审计")
    void shouldAuditListServicesSuccess() {
        when(dockerClient.listServices()).thenReturn(List.of(new ServiceInfo("folypay-mall", "running", "img", "9230")));

        opsService.listServices();

        verify(auditLogger).success(eq("list_services"), eq(""), contains("whitelist"),
            anyLong(), eq("count=1"));
    }

    @Test
    @DisplayName("白名单外服务被拒绝并写入拒绝审计")
    void shouldAuditServiceStatusRejection() {
        OpsRejectedException ex = assertThrows(OpsRejectedException.class,
            () -> opsService.serviceStatus("folypay-credit"));

        assertTrue(ex.getMessage().contains("不在运维白名单内"));
        verify(dockerClient, never()).serviceStatus(anyString());
        verify(auditLogger).rejected(eq("service_status"), eq("folypay-credit"), anyString(), anyLong(),
            contains("不在运维白名单内"));
    }

    @Test
    @DisplayName("自发布被拒绝并写入拒绝审计")
    void shouldAuditSelfDeployRejection() {
        OpsServiceWhitelist selfWhitelist = new OpsServiceWhitelist(List.of("folypay-mcp-db"));
        OpsService selfService = new OpsService(properties, selfWhitelist, dockerClient, logReader, deployer, auditLogger);

        OpsRejectedException ex = assertThrows(OpsRejectedException.class,
            () -> selfService.deployService("folypay-mcp-db", null));

        assertTrue(ex.getMessage().contains("不允许通过 folypay-mcp-db 发布自身服务"));
        verify(deployer, never()).deploy(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
        verify(auditLogger).rejected(eq("deploy_service"), eq("folypay-mcp-db"), anyString(), anyLong(),
            contains("不允许通过 folypay-mcp-db 发布自身服务"));
    }

    @Test
    @DisplayName("发布脚本失败返回结果并写入失败审计")
    void shouldAuditDeployFailureResult() {
        DeployResult failure = new DeployResult("folypay-mall", false, 7, false,
            "发布失败（退出码 7）", "build failed", false, 120L);
        when(deployer.deploy("folypay-mall", null)).thenReturn(failure);

        DeployResult result = opsService.deployService("folypay-mall", null);

        assertTrue(!result.success());
        verify(auditLogger).failed(eq("deploy_service"), eq("folypay-mall"), anyString(), anyLong(),
            eq("发布失败（退出码 7）"));
    }

    @Test
    @DisplayName("重启成功写入成功审计")
    void shouldAuditRestartSuccess() {
        when(dockerClient.restartService("folypay-mall")).thenReturn(
            new RestartResult("folypay-mall", true, 0, false, "重启成功", "", 50L));

        RestartResult result = opsService.restartService("folypay-mall");

        assertTrue(result.success());
        verify(auditLogger).success(eq("restart_service"), eq("folypay-mall"), eq("mode=docker_restart"),
            anyLong(), eq("重启成功"));
    }

    @Test
    @DisplayName("自重启被拒绝并写入拒绝审计")
    void shouldAuditSelfRestartRejection() {
        OpsServiceWhitelist selfWhitelist = new OpsServiceWhitelist(List.of("folypay-mcp-db"));
        OpsService selfService = new OpsService(properties, selfWhitelist, dockerClient, logReader, deployer, auditLogger);

        OpsRejectedException ex = assertThrows(OpsRejectedException.class,
            () -> selfService.restartService("folypay-mcp-db"));

        assertTrue(ex.getMessage().contains("不允许通过 folypay-mcp-db 重启自身服务"));
        verify(dockerClient, never()).restartService(anyString());
        verify(auditLogger).rejected(eq("restart_service"), eq("folypay-mcp-db"), anyString(), anyLong(),
            contains("不允许通过 folypay-mcp-db 重启自身服务"));
    }

    @Test
    @DisplayName("执行异常写入失败审计")
    void shouldAuditExecutionFailure() {
        when(dockerClient.listServices()).thenThrow(new OpsExecutionException("Docker 不可用"));

        OpsExecutionException ex = assertThrows(OpsExecutionException.class, () -> opsService.listServices());

        assertTrue(ex.getMessage().contains("Docker 不可用"));
        verify(auditLogger).failed(eq("list_services"), eq(""), anyString(), anyLong(), eq("Docker 不可用"));
    }

    @Test
    @DisplayName("运维开关关闭时拒绝调用并写入拒绝审计")
    void shouldRejectWhenOpsDisabled() {
        properties.getOps().setEnabled(false);

        OpsRejectedException ex = assertThrows(OpsRejectedException.class, () -> opsService.listServices());

        assertTrue(ex.getMessage().contains("MCP_OPS_ENABLED"));
        verify(auditLogger).rejected(eq("list_services"), eq(""), anyString(), anyLong(),
            contains("MCP_OPS_ENABLED"));
    }
}

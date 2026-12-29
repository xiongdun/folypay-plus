package com.folypay.mcpdb.ops;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * OpsServiceWhitelist 单元测试
 *
 * @author xiongdun
 * @since 2026/12/29
 */
@DisplayName("运维服务白名单")
class OpsServiceWhitelistTest {

    @Test
    @DisplayName("白名单服务可通过校验并返回日志目录")
    void shouldAllowWhitelistedService() {
        OpsServiceWhitelist whitelist = new OpsServiceWhitelist(List.of(" folypay-mall ", "folypay-credit", " "));

        assertEquals("folypay-mall", whitelist.requireAllowed("folypay-mall"));
        assertEquals("mall", whitelist.logDirName("folypay-mall"));
        assertEquals(List.of("folypay-credit", "folypay-mall"), whitelist.allowedServices());
        assertTrue(whitelist.isAllowed("folypay-credit"));
    }

    @Test
    @DisplayName("白名单外或未知服务被拒绝")
    void shouldRejectServiceNotAllowed() {
        OpsServiceWhitelist whitelist = new OpsServiceWhitelist(List.of("folypay-mall"));

        OpsRejectedException notWhitelisted = assertThrows(OpsRejectedException.class,
            () -> whitelist.requireAllowed("folypay-credit"));
        assertTrue(notWhitelisted.getMessage().contains("不在运维白名单内"));

        OpsRejectedException unknown = assertThrows(OpsRejectedException.class,
            () -> whitelist.requireAllowed("unknown-service"));
        assertTrue(unknown.getMessage().contains("不支持的服务"));

        OpsRejectedException blank = assertThrows(OpsRejectedException.class, () -> whitelist.requireAllowed(" "));
        assertTrue(blank.getMessage().contains("不能为空"));
    }

    @Test
    @DisplayName("空白名单拒绝所有请求")
    void shouldRejectWhenWhitelistEmpty() {
        OpsServiceWhitelist whitelist = new OpsServiceWhitelist(List.of());

        OpsRejectedException ex = assertThrows(OpsRejectedException.class, whitelist::requireConfigured);

        assertTrue(ex.getMessage().contains("MCP_OPS_SERVICES"));
    }

    @Test
    @DisplayName("禁止通过自身工具发布 folypay-mcp-db")
    void shouldRejectSelfDeploy() {
        OpsServiceWhitelist whitelist = new OpsServiceWhitelist(List.of("folypay-mcp-db", "folypay-mall"));

        OpsRejectedException ex = assertThrows(OpsRejectedException.class,
            () -> whitelist.requireDeployAllowed("folypay-mcp-db"));

        assertTrue(ex.getMessage().contains("不允许通过 folypay-mcp-db 发布自身服务"));
        assertEquals("folypay-mall", whitelist.requireDeployAllowed("folypay-mall"));
    }

    @Test
    @DisplayName("禁止通过自身工具重启 folypay-mcp-db")
    void shouldRejectSelfRestart() {
        OpsServiceWhitelist whitelist = new OpsServiceWhitelist(List.of("folypay-mcp-db", "folypay-risk"));

        OpsRejectedException ex = assertThrows(OpsRejectedException.class,
            () -> whitelist.requireRestartAllowed("folypay-mcp-db"));

        assertTrue(ex.getMessage().contains("不允许通过 folypay-mcp-db 重启自身服务"));
        assertEquals("folypay-risk", whitelist.requireRestartAllowed("folypay-risk"));
    }
}

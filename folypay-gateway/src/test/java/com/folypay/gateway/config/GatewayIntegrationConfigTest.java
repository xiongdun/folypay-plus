package com.folypay.gateway.config;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 外部集成公共地址与网关白名单配置回归。
 */
class GatewayIntegrationConfigTest {

    private static final Pattern PUBLIC_BASE_URL = Pattern.compile(
        "(?m)^\\s*public-gateway-base-url:\\s*(\\S+)\\s*$");

    @Test
    void publicGatewayBaseUrlUsesEnvironmentVariable() throws Exception {
        String yaml = readProjectFile("script/config/nacos/application-common.yml");
        Matcher matcher = PUBLIC_BASE_URL.matcher(yaml);
        assertTrue(matcher.find(), "缺少公网网关基址配置");
        assertTrue(isExternalizedWithEmptyDefault(matcher.group(1), "INTEGRATION_PUBLIC_GATEWAY_BASE_URL"));
        assertFalse(isExternalizedWithEmptyDefault("https://gateway.example.com", "INTEGRATION_PUBLIC_GATEWAY_BASE_URL"),
            "字面地址不应通过环境化校验");
    }

    @Test
    void gatewayAddsOnlyImplementedFoalEventCallback() throws Exception {
        String yaml = readProjectFile("script/config/nacos/folypay-gateway.yml");
        String whitelist = yaml.substring(0, yaml.indexOf("spring:"));

        List<String> existing = List.of(
            "/resource/sms/code",
            "/mall/health",
            "/mall/app/home",
            "/mall/app/category/**",
            "/mall/app/goods/**",
            "/mall/app/store/**",
            "/credit/health",
            "/risk/health"
        );
        existing.forEach(path -> assertTrue(whitelist.contains("- " + path), "既有白名单被移除: " + path));

        String lowerCase = whitelist.toLowerCase();
        assertFalse(lowerCase.contains("callback/**"), "不应开放通配回调地址");
        assertFalse(lowerCase.contains("/payment/callback"), "不应开放未实现的通用支付回调");
        assertFalse(lowerCase.contains("/notify"), "不应提前开放通知地址");
        assertTrue(lowerCase.contains("- /mall/integration/foal/events"), "实际 FOAL 事件处理方应开放精确路径");
        assertEquals(1, whitelist.lines().map(String::trim)
            .filter(line -> line.startsWith("- /") && line.toLowerCase().contains("foal")).count(), "只能开放一个 FOAL 路径");
        assertTrue(lowerCase.contains("- /credit/integration/identity/kynect/return"),
            "已实现的ChromaLive回跳处理器应开放精确路径");
        assertEquals(1, whitelist.lines().map(String::trim)
            .filter(line -> line.startsWith("- /") && line.toLowerCase().contains("kynect")).count(), "只能开放一个 Kynect 路径");
        assertTrue(lowerCase.contains("- /credit/integration/payment/cashier/callback"),
            "已实现的原始报文验签支付回调应只开放精确路径");
        assertEquals(1, whitelist.lines().map(String::trim)
            .filter(line -> line.startsWith("- /") && line.toLowerCase().contains("payment")).count(),
            "只能开放一个支付回调路径");
        List<String> integrationWhitelist = whitelist.lines().map(String::trim)
            .filter(line -> line.startsWith("- /") && line.toLowerCase().contains("/integration/")).toList();
        assertEquals(List.of("- /mall/integration/foal/events", "- /credit/integration/identity/kynect/return",
                "- /credit/integration/payment/cashier/callback"),
            integrationWhitelist, "只能开放已有处理器和验签边界的精确外部集成路径");
        String logFilter = readProjectFile(
            "folypay-gateway/src/main/java/com/folypay/gateway/filter/GlobalLogFilter.java");
        assertTrue(logFilter.contains("\"/credit/integration/payment/cashier/callback\""));
        assertTrue(logFilter.contains("网关不得记录完整 VIN、CLABE、卡信息或支付报文"));
    }

    private boolean isExternalizedWithEmptyDefault(String value, String environmentVariable) {
        return ("${" + environmentVariable + ":}").equals(value);
    }

    private String readProjectFile(String relativePath) throws Exception {
        Path current = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        while (current != null) {
            Path candidate = current.resolve(relativePath);
            if (Files.exists(candidate)) {
                return Files.readString(candidate);
            }
            current = current.getParent();
        }
        assertNotNull(null, "未找到项目文件: " + relativePath);
        return "";
    }
}

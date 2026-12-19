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
        assertFalse(lowerCase.contains("callback"), "不应提前开放通用回调地址");
        assertFalse(lowerCase.contains("/notify"), "不应提前开放通知地址");
        assertTrue(lowerCase.contains("- /mall/integration/foal/events"), "实际 FOAL 事件处理方应开放精确路径");
        assertEquals(1, lowerCase.lines().filter(line -> line.contains("foal")).count(), "只能开放一个 FOAL 路径");
        assertFalse(lowerCase.contains("cashier"), "不应提前开放收银台地址");
        assertFalse(lowerCase.contains("/integration/") && !lowerCase.contains("/mall/integration/foal/events"),
            "除已处理 FOAL 事件外不应开放通用外部集成地址");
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

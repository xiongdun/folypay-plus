package com.folypay.credit.core.impl;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 内部远程契约与外部供应商配置的边界回归。
 */
class ExternalIntegrationBoundaryTest {

    @Test
    void creditUsesDubboRiskContractWithoutExternalRiskEngineProperties() throws Exception {
        String dubbo = readProjectFile(
            "folypay-modules/folypay-credit/src/main/java/com/folypay/credit/core/impl/DubboRiskServiceImpl.java");
        assertTrue(dubbo.contains("RemoteRiskService"));
        assertTrue(dubbo.contains("@DubboReference"));
        assertTrue(dubbo.contains("havingValue = \"dubbo\", matchIfMissing = true"));

        String mock = readProjectFile(
            "folypay-modules/folypay-credit/src/main/java/com/folypay/credit/core/impl/MockRiskServiceImpl.java");
        assertTrue(mock.contains("@Profile(\"!prod & !production\")"));

        String application = readProjectFile("folypay-modules/folypay-credit/src/main/resources/application.yml");
        assertTrue(application.contains("mode: dubbo"));

        String nacos = readProjectFile("script/config/nacos/folypay-credit.yml");
        assertFalse(nacos.contains("risk.engine."), "credit 不应持有外部风控地址或凭证");
        try (Stream<Path> paths = Files.walk(projectPath("folypay-modules/folypay-credit/src/main"))) {
            boolean leaked = paths.filter(Files::isRegularFile)
                .map(ExternalIntegrationBoundaryTest::readUnchecked)
                .anyMatch(content -> content.contains("risk.engine."));
            assertFalse(leaked, "credit 主代码不应出现旧外部风控配置键");
        }
    }

    @Test
    void mallAndCreditKeepExistingDubboContracts() throws Exception {
        String mallClient = readProjectFile(
            "folypay-modules/folypay-mall/src/main/java/com/folypay/mall/credit/MallCreditService.java");
        assertTrue(mallClient.contains("RemoteCreditService"));
        assertTrue(mallClient.contains("@DubboReference"));
        assertFalse(mallClient.contains("RestTemplate"));
        assertFalse(mallClient.contains("HttpClient"));
        assertFalse(mallClient.contains("credit.base-url"));

        String mallCallback = readProjectFile(
            "folypay-modules/folypay-credit/src/main/java/com/folypay/credit/notify/MallNotifyDeliveryService.java");
        assertTrue(mallCallback.contains("RemoteMallService"));
        assertTrue(mallCallback.contains("@DubboReference"));
    }

    private static String readUnchecked(Path path) {
        try {
            return Files.readString(path);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private Path projectPath(String relativePath) {
        Path current = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        while (current != null) {
            Path candidate = current.resolve(relativePath);
            if (Files.exists(candidate)) {
                return candidate;
            }
            current = current.getParent();
        }
        assertNotNull(null, "未找到项目路径: " + relativePath);
        return Path.of(".");
    }

    private String readProjectFile(String relativePath) throws Exception {
        return Files.readString(projectPath(relativePath));
    }
}

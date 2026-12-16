package com.folypay.credit.liteflow;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * credit LiteFlow 显式规则源及迁移后节点职责回归。
 */
class CreditLiteFlowChainTest {

    @Test
    void testMigratedDecisionNodesRemovedFromCreditAndLoanChains() throws Exception {
        String xml;
        try (InputStream input = getClass().getResourceAsStream("/liteflow/credit-chain.el.xml")) {
            assertNotNull(input);
            xml = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
        String credit = chainBody(xml, "credit_audit_chain");
        String loan = chainBody(xml, "loan_audit_chain");
        assertEquals("THEN(ocr,kyc,buro);", credit);
        assertEquals("THEN(lineCheck,loanRate);", loan);
        assertTrue(xml.contains("名单、反欺诈、风险评分和额度建议已收敛至risk"));
        assertTrue(xml.contains("放款前由disburse再次独立校验"));
    }

    @Test
    void testNacosDeclaresRuleSourceAndRecoveryJobsConfiguration() throws Exception {
        Path current = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        Path config = null;
        while (current != null) {
            Path candidate = current.resolve("script/config/nacos/folypay-credit.yml");
            if (Files.exists(candidate)) {
                config = candidate;
                break;
            }
            current = current.getParent();
        }
        assertNotNull(config, "未找到credit Nacos配置");
        String yaml = Files.readString(config);
        assertTrue(yaml.contains("rule-source: classpath:liteflow/*.el.xml"));
        assertTrue(yaml.contains("outbox-batch-size: 100"));
        assertTrue(yaml.contains("reconcile-batch-size: 100"));
        assertTrue(yaml.contains("snail-job:"));
    }

    private String chainBody(String xml, String chainName) {
        String marker = "<chain name=\"" + chainName + "\">";
        int start = xml.indexOf(marker);
        assertTrue(start >= 0);
        int end = xml.indexOf("</chain>", start);
        String body = xml.substring(start + marker.length(), end);
        return body.replaceAll("\\s+", "");
    }
}

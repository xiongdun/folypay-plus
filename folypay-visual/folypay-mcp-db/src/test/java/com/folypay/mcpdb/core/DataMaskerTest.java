package com.folypay.mcpdb.core;

import com.folypay.common.sensitive.core.SensitiveStrategy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * DataMasker 单元测试
 *
 * @author xiongdun
 * @since 2026/12/29
 */
@DisplayName("查询结果脱敏")
class DataMaskerTest {

    private final DataMasker dataMasker = new DataMasker(Map.of());

    @Test
    @DisplayName("手机号、身份证、银行卡、密码、令牌与邮箱按列名脱敏")
    void shouldMaskSensitiveColumns() {
        assertEquals("138****8000", dataMasker.mask("mobile_phone", "13800138000"));
        assertMasked("110101199001011234", dataMasker.mask("id_card_no", "110101199001011234"));
        assertMasked("6222020202021234", dataMasker.mask("bank_card_no", "6222020202021234"));
        assertMasked("secret123", dataMasker.mask("password", "secret123"));
        assertMasked("abcdefxyz", dataMasker.mask("access_token", "abcdefxyz"));
        assertMasked("test@example.com", dataMasker.mask("email", "test@example.com"));
        assertMasked("张三", dataMasker.mask("real_name", "张三"));
    }

    @Test
    @DisplayName("非敏感列保持原值，空值保持 null")
    void shouldKeepNonSensitiveValue() {
        assertEquals("ORD-001", dataMasker.mask("order_no", "ORD-001"));
        assertEquals(100, dataMasker.mask("amount", 100));
        assertNull(dataMasker.mask("mobile", null));
        assertTrue(dataMasker.strategyFor("order_no").isEmpty());
        assertTrue(dataMasker.strategyFor("mobile").isPresent());
    }

    @Test
    @DisplayName("支持额外脱敏规则")
    void shouldSupportExtraRules() {
        DataMasker custom = new DataMasker(Map.of("contract_no", "STRING_MASK"));
        Object masked = custom.mask("contract_no", "C123456789");
        assertNotEquals("C123456789", masked);
        assertTrue(String.valueOf(masked).contains("*"));
        assertTrue(custom.strategyFor("contract_no").isPresent());
    }

    @Test
    @DisplayName("非法脱敏策略抛出异常")
    void shouldRejectInvalidStrategyName() {
        assertThrows(IllegalStateException.class, () -> new DataMasker(Map.of("foo", "NOT_EXISTS")));
    }

    @Test
    @DisplayName("策略枚举可供配置引用")
    void shouldResolveStrategyEnum() {
        assertEquals(SensitiveStrategy.PHONE, dataMasker.strategyFor("customer_mobile").orElseThrow());
    }

    private void assertMasked(String raw, Object masked) {
        assertNotEquals(raw, masked);
        assertTrue(String.valueOf(masked).contains("*"), "脱敏结果应包含掩码: " + masked);
    }
}

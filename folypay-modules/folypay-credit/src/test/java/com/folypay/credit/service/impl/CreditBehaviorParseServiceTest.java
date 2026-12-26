package com.folypay.credit.service.impl;

import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.credit.config.properties.CreditBehaviorProperties;
import com.folypay.credit.domain.CreditCustomerBehavior;
import com.folypay.credit.domain.CreditCustomerBehaviorItem;
import com.folypay.credit.mapper.CreditCustomerBehaviorItemMapper;
import com.folypay.credit.mapper.CreditCustomerBehaviorMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("通讯录/已装应用/位置/通话文件安全解析、幂等与到期清理")
class CreditBehaviorParseServiceTest {

    private static final String FILE_KEY = "1234567890123456";

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private CreditCustomerBehaviorMapper behaviorMapper;
    private CreditCustomerBehaviorItemMapper itemMapper;
    private CreditBehaviorProperties properties;
    private CreditBehaviorParseServiceImpl service;

    @BeforeEach
    void setUp() {
        behaviorMapper = mock(CreditCustomerBehaviorMapper.class);
        itemMapper = mock(CreditCustomerBehaviorItemMapper.class);
        properties = new CreditBehaviorProperties();
        properties.setFileEncryptKey(FILE_KEY);
        properties.setHashKey("env-behavior-hash-key");
        properties.setHashKeyVersion("v1");
        properties.setFileRetentionDays(30);
        service = spy(new CreditBehaviorParseServiceImpl(behaviorMapper, itemMapper, properties, jsonMapper));
    }

    @Test
    @DisplayName("解析通讯录输出聚合摘要与哈希特征，不输出任何明文")
    void shouldParseContactBookIntoAggregateSummaryAndHashes() {
        String raw = "[{\"phone\":\"+525511110001\",\"name\":\"Juan Perez\"},"
            + "{\"phone\":\"+525511110001\",\"name\":\"Juan Perez\"},"
            + "{\"phone\":\"+525511110002\",\"name\":\"Maria Lopez\"}]";
        CreditCustomerBehavior behavior = behavior(1L, "CONTACT_BOOK", encrypt(raw));
        when(behaviorMapper.selectById(1L)).thenReturn(behavior);
        when(behaviorMapper.updateById(any(CreditCustomerBehavior.class))).thenReturn(1);
        when(itemMapper.countByBehaviorId(1L)).thenReturn(0L);
        when(itemMapper.insertBatch(anyList())).thenReturn(true);
        doReturn(encrypt(raw)).when(service).readEncryptedFile("credit/behavior/1.enc");

        String summary = service.parse(1L);

        ArgumentCaptor<CreditCustomerBehavior> behaviorCaptor = ArgumentCaptor.forClass(CreditCustomerBehavior.class);
        verify(behaviorMapper).updateById(behaviorCaptor.capture());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<CreditCustomerBehaviorItem>> itemCaptor = ArgumentCaptor.forClass(List.class);
        verify(itemMapper).insertBatch(itemCaptor.capture());
        String remark = behaviorCaptor.getValue().getRemark();
        List<CreditCustomerBehaviorItem> items = itemCaptor.getValue();
        Map<String, Object> parsed = jsonMapper.readValue(summary, Map.class);
        assertAll(
            () -> assertTrue(remark.startsWith("PARSED:")),
            () -> assertTrue(remark.length() <= 500),
            () -> assertEquals("CONTACT_BOOK", parsed.get("type")),
            () -> assertEquals(3, parsed.get("recordCount")),
            () -> assertEquals(3, parsed.get("validCount")),
            () -> assertEquals(0, parsed.get("invalidCount")),
            () -> assertEquals(2, parsed.get("distinctHashCount")),
            () -> assertEquals(1, parsed.get("duplicateCount")),
            () -> assertEquals(0.3333, ((Number) parsed.get("duplicateRatio")).doubleValue()),
            () -> assertEquals(2, parsed.get("maxHashFrequency")),
            () -> assertEquals(2, parsed.get("distinctContactCount")),
            () -> assertEquals("v1", parsed.get("hashKeyVersion")),
            () -> assertEquals(2, items.size()),
            () -> assertTrue(items.stream().allMatch(item -> item.getHashValue().length() == 64)),
            () -> assertTrue(items.stream().allMatch(item -> "PHONE".equals(item.getHashType()))),
            () -> assertTrue(items.stream().allMatch(item -> "v1".equals(item.getKeyVersion()))),
            () -> assertFalse(remark.contains("+525511110001")),
            () -> assertFalse(remark.contains("Juan Perez")),
            () -> assertFalse(summary.contains("+525511110002")),
            () -> assertFalse(summary.contains("Maria Lopez")),
            () -> assertTrue(items.stream().noneMatch(item -> item.getHashValue().contains("+525511110001")))
        );
    }

    @Test
    @DisplayName("四种行为文件均按类型产出摘要且不包含明文")
    void shouldParseAllSupportedBehaviorTypes() {
        Map<Long, CreditCustomerBehavior> behaviors = Map.of(
            11L, behavior(11L, "INSTALLED_APPS", encrypt("[{\"package\":\"com.bank.app\"},"
                + "{\"package\":\"com.bank.app\"},{\"package\":\"com.shop.app\"}]")),
            12L, behavior(12L, "LOCATION_HISTORY", encrypt("[{\"lat\":19.43261,\"lng\":-99.13321},"
                + "{\"lat\":19.43262,\"lng\":-99.13322},{\"lat\":19.44000,\"lng\":-99.14000}]")),
            13L, behavior(13L, "CALL_LOG", encrypt("[{\"phone\":\"+525512340001\",\"time\":\"2026-12-20T23:10:00\"},"
                + "{\"phone\":\"+525512340002\",\"time\":\"2026-12-20T10:00:00\"}]")),
            14L, behavior(14L, "CONTACT_BOOK", encrypt("[{\"phone\":\"+525512340001\",\"name\":\"Secret Name\"}]"))
        );
        behaviors.values().forEach(item -> when(behaviorMapper.selectById(item.getId())).thenReturn(item));
        when(behaviorMapper.updateById(any(CreditCustomerBehavior.class))).thenReturn(1);
        when(itemMapper.countByBehaviorId(any())).thenReturn(1L);
        for (Map.Entry<Long, CreditCustomerBehavior> entry : behaviors.entrySet()) {
            String raw = switch (entry.getValue().getBehaviorType()) {
                case "INSTALLED_APPS" -> "[{\"package\":\"com.bank.app\"},{\"package\":\"com.bank.app\"},"
                    + "{\"package\":\"com.shop.app\"}]";
                case "LOCATION_HISTORY" -> "[{\"lat\":19.43261,\"lng\":-99.13321},"
                    + "{\"lat\":19.43262,\"lng\":-99.13322},{\"lat\":19.44000,\"lng\":-99.14000}]";
                case "CALL_LOG" -> "[{\"phone\":\"+525512340001\",\"time\":\"2026-12-20T23:10:00\"},"
                    + "{\"phone\":\"+525512340002\",\"time\":\"2026-12-20T10:00:00\"}]";
                default -> "[{\"phone\":\"+525512340001\",\"name\":\"Secret Name\"}]";
            };
            doReturn(encrypt(raw)).when(service).readEncryptedFile("credit/behavior/" + entry.getKey() + ".enc");
        }

        String apps = service.parse(11L);
        String location = service.parse(12L);
        String calls = service.parse(13L);
        String contacts = service.parse(14L);

        assertAll(
            () -> assertTrue(apps.contains("\"type\":\"INSTALLED_APPS\"")),
            () -> assertTrue(apps.contains("\"distinctPackageCount\":2")),
            () -> assertTrue(location.contains("\"type\":\"LOCATION_HISTORY\"")),
            () -> assertTrue(location.contains("\"distinctLocationGrids\":2")),
            () -> assertTrue(calls.contains("\"type\":\"CALL_LOG\"")),
            () -> assertTrue(calls.contains("\"distinctHashCount\":2")),
            () -> assertTrue(contacts.contains("\"type\":\"CONTACT_BOOK\"")),
            () -> assertFalse(apps.contains("com.bank.app")),
            () -> assertFalse(location.contains("19.43261")),
            () -> assertFalse(calls.contains("+525512340001")),
            () -> assertFalse(contacts.contains("Secret Name")),
            () -> verify(itemMapper, never()).insertBatch(anyList())
        );
    }

    @Test
    @DisplayName("重复解析同一行为文件保持幂等，不重复读取文件与写入哈希")
    void shouldBeIdempotentOnRepeatedParse() {
        String raw = "[{\"phone\":\"+525511110001\"}]";
        CreditCustomerBehavior behavior = behavior(21L, "CONTACT_BOOK", encrypt(raw));
        when(behaviorMapper.selectById(21L)).thenReturn(behavior);
        when(behaviorMapper.updateById(any(CreditCustomerBehavior.class))).thenReturn(1);
        when(itemMapper.countByBehaviorId(21L)).thenReturn(0L);
        doReturn(encrypt(raw)).when(service).readEncryptedFile("credit/behavior/21.enc");

        String first = service.parse(21L);
        String second = service.parse(21L);

        assertEquals(first, second);
        verify(service, times(1)).readEncryptedFile("credit/behavior/21.enc");
        verify(itemMapper, times(1)).insertBatch(anyList());
        verify(behaviorMapper, times(1)).updateById(any(CreditCustomerBehavior.class));
    }

    @Test
    @DisplayName("到期清理删除加密文件并标记记录，重复清理不再删除")
    void shouldCleanupExpiredFileOnlyOnce() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 26, 12, 0);
        CreditCustomerBehavior expired = behavior(31L, "CALL_LOG", new byte[0]);
        expired.setCreateTime(now.minusDays(45));
        expired.setRemark("PARSED:{}");
        when(behaviorMapper.selectExpiredForCleanup(now.minusDays(30), 500)).thenReturn(List.of(expired));
        when(behaviorMapper.updateById(any(CreditCustomerBehavior.class))).thenReturn(1);
        doNothing().when(service).deleteEncryptedFile("credit/behavior/31.enc");

        int cleaned = service.cleanupExpired(now);

        ArgumentCaptor<CreditCustomerBehavior> captor = ArgumentCaptor.forClass(CreditCustomerBehavior.class);
        verify(service).deleteEncryptedFile("credit/behavior/31.enc");
        verify(behaviorMapper).updateById(captor.capture());
        assertAll(
            () -> assertEquals(1, cleaned),
            () -> assertTrue(captor.getValue().getRemark().startsWith("EXPIRED:")),
            () -> assertEquals(now, captor.getValue().getUpdateTime())
        );

        when(behaviorMapper.selectExpiredForCleanup(now.minusDays(30), 500)).thenReturn(List.of());
        assertEquals(0, service.cleanupExpired(now));
        verify(service, times(1)).deleteEncryptedFile("credit/behavior/31.enc");
    }

    @Test
    @DisplayName("已过期清理记录不再解析")
    void shouldSkipExpiredRecordOnParse() {
        CreditCustomerBehavior expired = behavior(41L, "CONTACT_BOOK", new byte[0]);
        expired.setRemark("EXPIRED:2026-12-26T12:00");
        when(behaviorMapper.selectById(41L)).thenReturn(expired);

        assertNull(service.parse(41L));
        verify(service, never()).readEncryptedFile(any());
        verify(behaviorMapper, never()).updateById(any(CreditCustomerBehavior.class));
    }

    private CreditCustomerBehavior behavior(Long id, String type, byte[] encrypted) {
        CreditCustomerBehavior behavior = new CreditCustomerBehavior();
        behavior.setId(id);
        behavior.setApplyId(100L + id);
        behavior.setCustomerId(200L + id);
        behavior.setBehaviorType(type);
        behavior.setFileKey("credit/behavior/" + id + ".enc");
        behavior.setFileHash("hash-" + id);
        behavior.setRecordCount(3);
        return behavior;
    }

    private byte[] encrypt(String text) {
        String base64 = Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
        return EncryptUtils.encryptByAesHex(base64, FILE_KEY).getBytes(StandardCharsets.UTF_8);
    }
}

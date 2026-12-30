package com.folypay.risk.service;

import cn.hutool.extra.spring.SpringUtil;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.domain.RiskListEntry;
import com.folypay.risk.domain.bo.RiskListEntryBo;
import com.folypay.risk.domain.vo.RiskListEntryVo;
import com.folypay.risk.domain.vo.RiskListMatchResultVo;
import com.folypay.risk.enums.RiskListUnavailablePolicy;
import com.folypay.risk.mapper.RiskListEntryMapper;
import com.folypay.risk.service.impl.RiskListEntryServiceImpl;
import io.github.linpeilie.Converter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 名单时点、版本和不可用语义的离线测试。
 */
@DisplayName("风险名单服务")
class RiskListEntryServiceImplTest {

    private static final LocalDateTime DECISION_TIME = LocalDateTime.of(2026, 12, 15, 12, 0);

    private RiskListEntryMapper mapper;
    private RiskListEntryServiceImpl service;

    @BeforeAll
    static void initializeConverter() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("converter", new Converter());
        context.refresh();
        new SpringUtil().setApplicationContext(context);
    }

    @BeforeEach
    void setUp() {
        mapper = mock(RiskListEntryMapper.class);
        service = new RiskListEntryServiceImpl(mapper);
    }

    @Test
    @DisplayName("仅返回决策时点有效记录，排除未来、过期、边界失效和停用记录")
    void shouldReturnOnlyEffectiveEntriesAtDecisionTime() {
        RiskListEntryVo active = entry(1L, "ACTIVE", DECISION_TIME.minusDays(2), DECISION_TIME.plusDays(2));
        RiskListEntryVo expired = entry(2L, "ACTIVE", DECISION_TIME.minusDays(3), DECISION_TIME.minusSeconds(1));
        RiskListEntryVo boundaryExpired = entry(3L, "ACTIVE", DECISION_TIME.minusDays(3), DECISION_TIME);
        RiskListEntryVo future = entry(4L, "ACTIVE", DECISION_TIME.plusSeconds(1), null);
        RiskListEntryVo inactive = entry(5L, "INACTIVE", DECISION_TIME.minusDays(2), null);
        when(mapper.selectEffective("CUSTOMER", "hash-1", DECISION_TIME))
            .thenReturn(List.of(active, expired, boundaryExpired, future, inactive));

        List<RiskListEntryVo> result = service.queryEffective("CUSTOMER", "hash-1", DECISION_TIME);

        assertEquals(List.of(active), result);
    }

    @Test
    @DisplayName("名单不可用时快速失败或显式降级，均不伪装成正常未命中")
    void shouldDistinguishUnavailableFromNoHit() {
        when(mapper.selectEffective("CUSTOMER", "hash-1", DECISION_TIME))
            .thenThrow(new IllegalStateException("database unavailable"));

        RiskListUnavailableException failure = assertThrows(RiskListUnavailableException.class,
            () -> service.matchEffective("CUSTOMER", "hash-1", DECISION_TIME,
                RiskListUnavailablePolicy.FAIL_FAST));
        RiskListMatchResultVo degraded = service.matchEffective("CUSTOMER", "hash-1", DECISION_TIME,
            RiskListUnavailablePolicy.DEGRADE);

        assertAll(
            () -> assertEquals(RiskListUnavailableException.ERROR_CODE, failure.getErrorCode()),
            () -> assertFalse(degraded.available()),
            () -> assertTrue(degraded.degraded()),
            () -> assertEquals(RiskListUnavailableException.ERROR_CODE, degraded.degradeCode()),
            () -> assertTrue(degraded.entries().isEmpty())
        );
    }

    @Test
    @DisplayName("名单版本变化追加新记录，不更新历史版本")
    void shouldAppendNewVersionWithoutUpdatingHistory() {
        RiskListEntry existing = new RiskListEntry();
        existing.setEntryId(1L);
        existing.setListType("BLACK");
        existing.setSubjectType("CUSTOMER");
        existing.setSubjectHash("hash-1");
        existing.setListVersion("LIST-V1");
        existing.setReason("history unchanged");
        when(mapper.selectById(1L)).thenReturn(existing);
        when(mapper.insert(any(RiskListEntry.class))).thenAnswer(invocation -> {
            RiskListEntry inserted = invocation.getArgument(0);
            inserted.setEntryId(2L);
            return 1;
        });
        RiskListEntryBo bo = validBo();
        bo.setEntryId(1L);
        bo.setListVersion("LIST-V2");

        assertTrue(service.updateByBo(bo));

        assertAll(
            () -> assertEquals(2L, bo.getEntryId()),
            () -> assertEquals("LIST-V1", existing.getListVersion()),
            () -> assertEquals("history unchanged", existing.getReason())
        );
        verify(mapper).insert(any(RiskListEntry.class));
        verify(mapper, never()).updateById(any(RiskListEntry.class));
    }

    @Test
    @DisplayName("新增时按对象原值派生检索哈希并补齐缺省策略动作")
    void shouldDeriveHashFromSubjectValueAndDefaultAction() {
        RiskListEntryBo bo = validBo();
        bo.setSubjectHash(null);
        bo.setSubjectValue("customer-001");
        bo.setStrategyAction(null);
        when(mapper.insert(any(RiskListEntry.class))).thenAnswer(invocation -> {
            RiskListEntry inserted = invocation.getArgument(0);
            inserted.setEntryId(9L);
            assertEquals(EncryptUtils.encryptBySha256("customer-001"), inserted.getSubjectHash());
            assertEquals("NONE", inserted.getStrategyAction());
            return 1;
        });

        assertTrue(service.insertByBo(bo));

        assertEquals(9L, bo.getEntryId());
        verify(mapper).insert(any(RiskListEntry.class));
    }

    @Test
    @DisplayName("编辑时缺少敏感对象字段则保留原对象值与哈希")
    void shouldPreserveSubjectIdentityWhenEditingWithoutSensitiveFields() {
        RiskListEntry existing = new RiskListEntry();
        existing.setEntryId(1L);
        existing.setListType("BLACK");
        existing.setSubjectType("CUSTOMER");
        existing.setSubjectHash("hash-1");
        existing.setSubjectValue("secret-encrypted");
        existing.setSourceType("MANUAL");
        existing.setReasonCode("FRAUD");
        existing.setListVersion("LIST-V1");
        existing.setStrategyAction("MANUAL");
        existing.setEffectiveTime(DECISION_TIME.minusDays(1));
        existing.setEntryStatus("ACTIVE");
        when(mapper.selectById(1L)).thenReturn(existing);
        when(mapper.updateById(any(RiskListEntry.class))).thenAnswer(invocation -> {
            RiskListEntry update = invocation.getArgument(0);
            assertEquals("hash-1", update.getSubjectHash());
            assertEquals("secret-encrypted", update.getSubjectValue());
            return 1;
        });
        RiskListEntryBo bo = validBo();
        bo.setEntryId(1L);
        bo.setSubjectHash(null);
        bo.setSubjectValue(null);
        bo.setReason("updated without sensitive permission");

        assertTrue(service.updateByBo(bo));

        verify(mapper).updateById(any(RiskListEntry.class));
        verify(mapper, never()).insert(any(RiskListEntry.class));
    }

    private RiskListEntryBo validBo() {
        RiskListEntryBo bo = new RiskListEntryBo();
        bo.setListType("BLACK");
        bo.setSubjectType("CUSTOMER");
        bo.setSubjectHash("hash-1");
        bo.setSourceType("MANUAL");
        bo.setReasonCode("FRAUD");
        bo.setListVersion("LIST-V1");
        bo.setStrategyAction("REJECT");
        bo.setEffectiveTime(DECISION_TIME.minusDays(1));
        bo.setEntryStatus("ACTIVE");
        return bo;
    }

    private RiskListEntryVo entry(Long id, String status, LocalDateTime effectiveTime,
                                  LocalDateTime expireTime) {
        RiskListEntryVo entry = new RiskListEntryVo();
        entry.setEntryId(id);
        entry.setListType("BLACK");
        entry.setSubjectType("CUSTOMER");
        entry.setSubjectHash("hash-1");
        entry.setListVersion("LIST-V1");
        entry.setEntryStatus(status);
        entry.setEffectiveTime(effectiveTime);
        entry.setExpireTime(expireTime);
        return entry;
    }
}

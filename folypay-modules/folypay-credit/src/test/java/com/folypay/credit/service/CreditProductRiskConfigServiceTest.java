package com.folypay.credit.service;

import cn.hutool.extra.spring.SpringUtil;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.CreditProductRiskConfig;
import com.folypay.credit.domain.bo.CreditProductRiskConfigBo;
import com.folypay.credit.domain.vo.CreditProductRiskConfigVo;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.credit.mapper.CreditProductRiskConfigMapper;
import io.github.linpeilie.Converter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("产品风险配置版本化：审批、定时生效、变更摘要与关闭自动生效")
class CreditProductRiskConfigServiceTest {

    private final CreditProductRiskConfigMapper configMapper = mock(CreditProductRiskConfigMapper.class);
    private final CreditProductMapper productMapper = mock(CreditProductMapper.class);
    private final Map<Long, CreditProductRiskConfig> store = new LinkedHashMap<>();
    private CreditProduct product;
    private CreditProductRiskConfigService service;

    @BeforeEach
    void setUp() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("converter", new Converter());
        context.refresh();
        new SpringUtil().setApplicationContext(context);
        product = new CreditProduct();
        product.setProductId(1L);
        product.setProductCode("CASH001");
        product.setProductName("现金贷");
        product.setProductType("CASH");
        when(productMapper.selectById(1L)).thenReturn(product);
        when(productMapper.updateById(any(CreditProduct.class))).thenAnswer(invocation -> 1);
        when(configMapper.insert(any(CreditProductRiskConfig.class))).thenAnswer(invocation -> {
            CreditProductRiskConfig config = invocation.getArgument(0);
            store.put(config.getRiskConfigId(), config);
            return 1;
        });
        when(configMapper.updateById(any(CreditProductRiskConfig.class))).thenAnswer(invocation -> {
            CreditProductRiskConfig config = invocation.getArgument(0);
            store.put(config.getRiskConfigId(), config);
            return 1;
        });
        when(configMapper.selectById(any())).thenAnswer(invocation -> store.get(invocation.getArgument(0)));
        when(configMapper.selectByProductId(1L)).thenAnswer(invocation -> List.copyOf(store.values()));
        when(configMapper.selectMaxVersion(1L)).thenAnswer(invocation -> store.values().stream()
            .map(CreditProductRiskConfig::getVersionNo).filter(v -> v != null).max(Integer::compareTo).orElse(0));
        when(configMapper.selectActiveByProductId(1L)).thenAnswer(invocation -> store.values().stream()
            .filter(config -> "ACTIVE".equals(config.getConfigStatus()))
            .max((left, right) -> Integer.compare(left.getVersionNo(), right.getVersionNo())).orElse(null));
        service = new CreditProductRiskConfigService(configMapper, productMapper, JsonMapper.builder().build());
    }

    @Test
    @DisplayName("创建配置草稿生成版本、摘要哈希与初始变更摘要并校验价格额度期限")
    void shouldCreateDraftWithHashAndSummary() {
        CreditProductRiskConfigVo vo = service.createDraft(bo("{\"A\":0.32,\"B\":0.28}", "Y", true));

        assertAll(
            () -> assertEquals(1, vo.getVersionNo()),
            () -> assertEquals("DRAFT", vo.getConfigStatus()),
            () -> assertEquals("Y", vo.getAutoEffectiveFlag()),
            () -> assertNotNull(vo.getConfigHash()),
            () -> assertEquals(64, vo.getConfigHash().length()),
            () -> assertTrue(vo.getChangeSummary().contains("initial")),
            () -> assertTrue(vo.getTermOptionsJson().contains("12"))
        );
    }

    @Test
    @DisplayName("新版本审批生效只作用于新申请：生效前旧版本命中，到期后新版本命中并替换当前配置")
    void shouldActivateNewVersionOnlyAfterEffectiveTime() {
        LocalDateTime now = LocalDateTime.now();
        CreditProductRiskConfigVo v1 = service.createDraft(bo("{\"A\":0.32}", "Y", false));
        service.submit(v1.getRiskConfigId(), "alice");
        service.approve(v1.getRiskConfigId(), "bob", "初始批准");
        assertEquals("ACTIVE", service.detail(v1.getRiskConfigId()).getConfigStatus());
        assertEquals(v1.getRiskConfigId(), product.getCurrentRiskConfigId());

        CreditProductRiskConfigBo v2Req = bo("{\"A\":0.30,\"B\":0.26}", "Y", false);
        v2Req.setBaseRate(new BigDecimal("0.30"));
        v2Req.setEffectiveTime(now.plusDays(2));
        CreditProductRiskConfigVo v2 = service.createDraft(v2Req);
        service.submit(v2.getRiskConfigId(), "alice");
        service.approve(v2.getRiskConfigId(), "bob", "调整利率");
        assertAll(
            () -> assertEquals(2, v2.getVersionNo()),
            () -> assertEquals("APPROVED", service.detail(v2.getRiskConfigId()).getConfigStatus()),
            () -> assertTrue(service.detail(v2.getRiskConfigId()).getChangeSummary().contains("riskGradeRatesJson")),
            () -> assertEquals(v1.getRiskConfigId(), service.resolveActive(1L, now.plusHours(1)).getRiskConfigId())
        );

        CreditProductRiskConfig active = service.resolveActive(1L, now.plusDays(3));

        assertAll(
            () -> assertNotNull(active),
            () -> assertEquals(v2.getRiskConfigId(), active.getRiskConfigId()),
            () -> assertEquals("ROLLED_BACK", service.detail(v1.getRiskConfigId()).getConfigStatus()),
            () -> assertEquals(v2.getRiskConfigId(), product.getCurrentRiskConfigId()),
            () -> assertEquals(0, new BigDecimal("0.30").compareTo(active.getBaseRate())),
            () -> assertTrue(service.detail(v1.getRiskConfigId()).getVersionNo() == 1)
        );
    }

    @Test
    @DisplayName("关闭自动生效授权后新配置为手动生效，既有配置版本与产品额度不受影响")
    void shouldSwitchAutoEffectiveWithoutTouchingExistingState() {
        CreditProductRiskConfigVo v1 = service.createDraft(bo("{\"A\":0.32}", "Y", false));
        service.submit(v1.getRiskConfigId(), "alice");
        service.approve(v1.getRiskConfigId(), "bob", "ok");
        BigDecimal productMin = product.getMinAmount();

        CreditProductRiskConfigBo v2Req = bo("{\"A\":0.32}", "N", true);
        CreditProductRiskConfigVo v2 = service.createDraft(v2Req);
        service.submit(v2.getRiskConfigId(), "alice");
        service.approve(v2.getRiskConfigId(), "bob", "关闭自动生效");
        CreditProductRiskConfig active = service.resolveActive(1L, LocalDateTime.now().plusMinutes(1));

        assertAll(
            () -> assertEquals("N", active.getAutoEffectiveFlag()),
            () -> assertEquals(v2.getRiskConfigId(), active.getRiskConfigId()),
            () -> assertEquals(v1.getRiskConfigId(), service.detail(v1.getRiskConfigId()).getRiskConfigId()),
            () -> assertEquals(productMin, product.getMinAmount()),
            () -> assertEquals(v2.getRiskConfigId(), product.getCurrentRiskConfigId())
        );
    }

    @Test
    @DisplayName("非法利率区间、等级档位、首付和月供收入比配置被拒绝")
    void shouldRejectInvalidConfig() {
        CreditProductRiskConfigBo rateOut = bo("{\"A\":0.90}", "Y", false);
        CreditProductRiskConfigBo badDti = bo("{\"A\":0.32}", "Y", false);
        badDti.setMaxDtiRate(new BigDecimal("1.5"));
        CreditProductRiskConfigBo badDown = bo("{\"A\":0.32}", "Y", false);
        badDown.setMinDownPaymentRate(new BigDecimal("-0.1"));
        CreditProductRiskConfigBo badTerms = bo("{\"A\":0.32}", "Y", false);
        badTerms.setTermOptionsJson("[0,12]");

        assertAll(
            () -> assertThrows(ServiceException.class, () -> service.createDraft(rateOut)),
            () -> assertThrows(ServiceException.class, () -> service.createDraft(badDti)),
            () -> assertThrows(ServiceException.class, () -> service.createDraft(badDown)),
            () -> assertThrows(ServiceException.class, () -> service.createDraft(badTerms)),
            () -> assertTrue(store.isEmpty())
        );
    }

    @Test
    @DisplayName("审批拒绝与回滚保留版本历史")
    void shouldRejectAndRollbackKeepingHistory() {
        CreditProductRiskConfigVo v1 = service.createDraft(bo("{\"A\":0.32}", "Y", false));
        service.submit(v1.getRiskConfigId(), "alice");
        service.approve(v1.getRiskConfigId(), "bob", "ok");
        CreditProductRiskConfigVo v2 = service.createDraft(bo("{\"A\":0.40}", "Y", false));
        service.submit(v2.getRiskConfigId(), "alice");
        assertEquals("REJECTED", service.reject(v2.getRiskConfigId(), "bob", "档位过高").getConfigStatus());
        CreditProductRiskConfigVo v3 = service.createDraft(bo("{\"A\":0.35}", "Y", false));
        service.submit(v3.getRiskConfigId(), "alice");
        service.approve(v3.getRiskConfigId(), "bob", "ok");

        CreditProductRiskConfigVo rolledBack = service.rollback(v3.getRiskConfigId(), "bob", "回退");

        assertAll(
            () -> assertEquals(v1.getRiskConfigId(), rolledBack.getRiskConfigId()),
            () -> assertEquals("ACTIVE", service.detail(v1.getRiskConfigId()).getConfigStatus()),
            () -> assertEquals("ROLLED_BACK", service.detail(v3.getRiskConfigId()).getConfigStatus()),
            () -> assertNull(service.resolveActive(1L, LocalDateTime.now().minusYears(1)))
        );
    }

    private CreditProductRiskConfigBo bo(String gradeRates, String autoEffective, boolean effectiveNow) {
        CreditProductRiskConfigBo bo = new CreditProductRiskConfigBo();
        bo.setProductId(1L);
        bo.setBaseRate(new BigDecimal("0.32"));
        bo.setMinInterestRate(new BigDecimal("0.20"));
        bo.setMaxInterestRate(new BigDecimal("0.45"));
        bo.setRiskPremiumCap(new BigDecimal("0.20"));
        bo.setRiskGradeRatesJson(gradeRates);
        bo.setCatCalcVersion("CAT_V1");
        bo.setMinAmount(new BigDecimal("500"));
        bo.setMaxAmount(new BigDecimal("20000"));
        bo.setTrialMinAmount(new BigDecimal("300"));
        bo.setTermOptionsJson("[3,6,9,12]");
        bo.setMinDownPaymentRate(new BigDecimal("0.10"));
        bo.setMaxDtiRate(new BigDecimal("0.40"));
        bo.setAutoEffectiveFlag(autoEffective);
        bo.setEffectiveTime(effectiveNow ? LocalDateTime.now().minusMinutes(1) : LocalDateTime.now());
        return bo;
    }
}

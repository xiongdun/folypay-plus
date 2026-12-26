package com.folypay.credit.service.impl;

import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.credit.api.domain.apply.ApplyHeader;
import com.folypay.credit.api.domain.apply.ApplyInfo;
import com.folypay.credit.api.domain.apply.CustomerBasicInfo;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.credit.core.RiskDecisionRequestFactory;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditOutboxEvent;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.mapper.CreditOutboxEventMapper;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 进件固定快照与Outbox持久化测试。
 */
@ExtendWith(MockitoExtension.class)
class CreditOutboxEventServiceImplTest {

    @Mock
    private CreditOutboxEventMapper outboxMapper;
    @Mock
    private CreditProductMapper productMapper;

    @Test
    void testEnqueuePersistsCompleteFixedSnapshotAndHash() {
        JsonMapper jsonMapper = new JsonMapper();
        CreditOutboxEventServiceImpl service = new CreditOutboxEventServiceImpl(outboxMapper,
            new RiskDecisionRequestFactory(null, null, productMapper, null), jsonMapper);
        when(outboxMapper.insert(any(CreditOutboxEvent.class))).thenAnswer(invocation -> {
            invocation.getArgument(0, CreditOutboxEvent.class).setOutboxId(10L);
            return 1;
        });
        CreditApply apply = new CreditApply();
        apply.setApplyId(1L);
        apply.setApplyNo("CA1");
        apply.setCustomerId(2L);
        apply.setProductId(3L);
        apply.setBuroScore(800);
        apply.setApplyAmount(new BigDecimal("5000"));
        apply.setApplyTerm(12);
        apply.setCreateTime(LocalDateTime.of(2026, 12, 15, 10, 0));
        RemoteApplyMessage message = new RemoteApplyMessage();
        ApplyHeader header = new ApplyHeader();
        header.setSeqNo("SEQ-1");
        message.setHeader(header);
        ApplyInfo applyInfo = new ApplyInfo();
        applyInfo.setApplyAmount(new BigDecimal("5000"));
        message.setApplyInfo(applyInfo);
        CustomerBasicInfo customer = new CustomerBasicInfo();
        customer.setCustomerName("Before");
        message.setCustomerInfo(customer);
        CreditProduct product = new CreditProduct();
        product.setInterestRate(new BigDecimal("0.120000"));
        when(productMapper.selectById(3L)).thenReturn(product);

        CreditOutboxEvent saved = service.enqueueCreditDecision(apply, message);
        customer.setCustomerName("After");
        apply.setApplyAmount(new BigDecimal("9999"));

        ArgumentCaptor<CreditOutboxEvent> captor = ArgumentCaptor.forClass(CreditOutboxEvent.class);
        verify(outboxMapper).insert(captor.capture());
        CreditOutboxEvent event = captor.getValue();
        assertEquals(10L, saved.getOutboxId());
        assertEquals("RISK_DECISION_REQUEST", event.getEventType());
        assertEquals(RiskDecisionRequestFactory.CREDIT_CONTEXT_VERSION, event.getContextVersion());
        assertEquals(EncryptUtils.encryptBySha256(event.getPayloadData()), event.getPayloadHash());
        RemoteRiskDecisionBo request = jsonMapper.readValue(event.getPayloadData(), RemoteRiskDecisionBo.class);
        assertEquals(new BigDecimal("5000"),
            new BigDecimal(request.getContextSnapshot().get("applyAmount").toString()));
        assertEquals(new BigDecimal("800"),
            new BigDecimal(request.getContextSnapshot().get("baseScore").toString()));
        assertEquals(RiskDecisionRequestFactory.OFFLINE_DATA_VERSION,
            request.getContextSnapshot().get("offlineDataVersion"));
        assertEquals(0, new BigDecimal("0.120000").compareTo(
            new BigDecimal(request.getContextSnapshot().get("baseRate").toString())));
        Map<?, ?> intake = (Map<?, ?>) request.getContextSnapshot().get("intake");
        Map<?, ?> customerSnapshot = (Map<?, ?>) intake.get("customerInfo");
        assertEquals("Before", customerSnapshot.get("customerName"));
        assertNotNull(intake.get("header"));
    }

    @Test
    void testEnqueueReevaluationLinksOriginalDecisionAndVerificationEvidence() {
        JsonMapper jsonMapper = new JsonMapper();
        CreditOutboxEventServiceImpl service = new CreditOutboxEventServiceImpl(outboxMapper,
            new RiskDecisionRequestFactory(null, null, productMapper, null), jsonMapper);
        when(outboxMapper.insert(any(CreditOutboxEvent.class))).thenAnswer(invocation -> {
            invocation.getArgument(0, CreditOutboxEvent.class).setOutboxId(11L);
            return 1;
        });
        CreditApply apply = new CreditApply();
        apply.setApplyId(1L);
        apply.setApplyNo("CA1");
        apply.setCustomerId(2L);
        apply.setProductId(3L);
        apply.setApplyAmount(new BigDecimal("5000"));
        apply.setApplyTerm(12);
        apply.setCreateTime(LocalDateTime.of(2026, 12, 15, 10, 0));
        RemoteApplyMessage message = new RemoteApplyMessage();
        ApplyHeader header = new ApplyHeader();
        header.setSeqNo("SEQ-1");
        message.setHeader(header);
        ApplyInfo applyInfo = new ApplyInfo();
        applyInfo.setApplyAmount(new BigDecimal("5000"));
        message.setApplyInfo(applyInfo);
        CreditProduct product = new CreditProduct();
        product.setInterestRate(new BigDecimal("0.120000"));
        when(productMapper.selectById(3L)).thenReturn(product);
        Map<String, Object> evidence = Map.of("verificationOrders",
            List.of(Map.of("verificationOrderId", 501L, "resultVersion", 2)));

        CreditOutboxEvent saved = service.enqueueCreditReevaluation(apply, message, "SU-88-1-R", 88L, evidence);

        ArgumentCaptor<CreditOutboxEvent> captor = ArgumentCaptor.forClass(CreditOutboxEvent.class);
        verify(outboxMapper).insert(captor.capture());
        CreditOutboxEvent event = captor.getValue();
        assertEquals(11L, saved.getOutboxId());
        assertEquals("CREDIT:SU-88-1-R", event.getEventId());
        assertEquals("SU-88-1-R", event.getRequestId());
        assertEquals(EncryptUtils.encryptBySha256(event.getPayloadData()), event.getPayloadHash());
        RemoteRiskDecisionBo request = jsonMapper.readValue(event.getPayloadData(), RemoteRiskDecisionBo.class);
        assertEquals("SU-88-1-R", request.getRequestId());
        assertEquals(88L, request.getOriginalDecisionId());
        assertEquals("STEP_UP", request.getExtensions().get("reassessmentTrigger"));
        assertEquals(88L, ((Number) request.getExtensions().get("originalDecisionId")).longValue());
        assertNotNull(request.getExtensions().get("stepUpEvidence"));
        assertNotNull(request.getContextSnapshot().get("stepUpEvidence"));
    }
}

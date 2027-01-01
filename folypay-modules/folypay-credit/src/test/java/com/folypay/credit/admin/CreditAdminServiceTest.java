package com.folypay.credit.admin;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.admin.config.CreditAdminProperties;
import com.folypay.credit.admin.domain.bo.CreditGrantCommandBo;
import com.folypay.credit.admin.domain.vo.CreditAdminReviewVo;
import com.folypay.credit.admin.domain.vo.CreditAuditTimelineVo;
import com.folypay.credit.admin.domain.vo.CreditCustomerAdminDetailVo;
import com.folypay.credit.admin.domain.vo.CreditCustomerSensitiveVo;
import com.folypay.credit.admin.domain.vo.CreditPayloadSummaryVo;
import com.folypay.credit.admin.domain.vo.CreditRemoteSummaryVo;
import com.folypay.credit.admin.service.CreditAdminAccessLogService;
import com.folypay.credit.admin.service.CreditAdminCommandExecutor;
import com.folypay.credit.admin.service.CreditAdminPermissionService;
import com.folypay.credit.admin.service.CreditAdminReviewService;
import com.folypay.credit.admin.service.CreditAuditAdminService;
import com.folypay.credit.admin.service.CreditCustomerAdminService;
import com.folypay.credit.admin.service.CreditGrantAdminService;
import com.folypay.credit.admin.service.CreditPayloadSummaryService;
import com.folypay.credit.admin.service.CreditRemoteSummaryService;
import com.folypay.credit.domain.CreditCustomerVerification;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.bo.CreditCustomerBo;
import com.folypay.credit.domain.vo.CreditApplyVo;
import com.folypay.credit.domain.vo.CreditCustomerVerificationVo;
import com.folypay.credit.domain.vo.CreditCustomerVo;
import com.folypay.credit.domain.vo.CreditCustomerBankVo;
import com.folypay.credit.domain.vo.CreditCustomerEmploymentVo;
import com.folypay.credit.domain.vo.CreditCustomerFinanceVo;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditCustomerAddressMapper;
import com.folypay.credit.mapper.CreditCustomerBankMapper;
import com.folypay.credit.mapper.CreditCustomerBuroMapper;
import com.folypay.credit.mapper.CreditCustomerConsentMapper;
import com.folypay.credit.mapper.CreditCustomerContactMapper;
import com.folypay.credit.mapper.CreditCustomerDeviceMapper;
import com.folypay.credit.mapper.CreditCustomerDocumentMapper;
import com.folypay.credit.mapper.CreditCustomerEmploymentMapper;
import com.folypay.credit.mapper.CreditCustomerFinanceMapper;
import com.folypay.credit.mapper.CreditCustomerGuarantorMapper;
import com.folypay.credit.mapper.CreditCustomerMapper;
import com.folypay.credit.mapper.CreditCustomerVerificationMapper;
import com.folypay.credit.mapper.CustomerInfoMapper;
import com.folypay.credit.service.ICreditApplyService;
import com.folypay.mall.api.RemoteMallService;
import com.folypay.risk.api.RemoteRiskService;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 管理端摘要、脱敏、局部降级、人工推翻入口和无记录时间线的单元回归。
 */
class CreditAdminServiceTest {

    private final JsonMapper jsonMapper = new JsonMapper();

    @Test
    void payloadSummaryContainsFieldNamesAndHashButNeverSensitiveValues() {
        CreditPayloadSummaryService service = new CreditPayloadSummaryService(jsonMapper);
        String raw = "{\"header\":{\"seqNo\":\"SEQ-1\"},\"customerInfo\":{\"curp\":\"SECRET-CURP\","
            + "\"mobile\":\"+525500001111\"},\"contacts\":[{\"phone\":\"SECRET-PHONE\"}]}";
        CreditPayloadSummaryVo summary = service.summarize(raw);
        assertTrue(summary.isParsed());
        assertTrue(summary.getSections().stream().anyMatch(section -> "customerInfo".equals(section.getName())
            && section.getFieldNames().contains("curp")));
        assertTrue(summary.getSections().stream().anyMatch(section -> "contacts".equals(section.getName())
            && section.getItemCount() == 1));
        String serialized = summary.toString();
        assertFalse(serialized.contains("SECRET-CURP"));
        assertFalse(serialized.contains("SECRET-PHONE"));
        assertTrue(summary.getSha256() != null && summary.getSha256().length() == 64);
        assertEquals(0, service.summarize("not-json").getSections().size());
    }

    @Test
    void riskAndMallSummariesReturnAvailableAuthorizedFieldsWithoutSensitiveVariables() {
        CreditRemoteSummaryService service = new CreditRemoteSummaryService();
        RemoteRiskService risk = mock(RemoteRiskService.class);
        RemoteMallService mall = mock(RemoteMallService.class);
        ReflectionTestUtils.setField(service, "remoteRiskService", risk);
        ReflectionTestUtils.setField(service, "remoteMallService", mall);
        RemoteRiskDecisionVo decision = new RemoteRiskDecisionVo();
        decision.setDecisionId(10L);
        decision.setProcessStatus("SUCCESS");
        decision.setRiskResult("PASS");
        decision.setRiskScore(new BigDecimal("720"));
        decision.setReasonCodes(List.of("R01"));
        decision.getExtensions().put("rawVariables", "SENSITIVE-RAW-VARIABLES");
        decision.getExtensions().put("stageVerdicts", List.of(
            Map.of("stage", "FRAUD", "verdict", "PASS"), Map.of("stage", "CREDIT", "verdict", "PASS")));
        when(risk.getDecision("CREDIT", "CA-1")).thenReturn(decision);
        CreditRemoteSummaryVo available = service.riskSummary("CREDIT", "CA-1");
        assertEquals("AVAILABLE", available.getStatus());
        assertTrue(((Map<?, ?>) available.getData()).containsKey("riskScore"));
        assertFalse(available.getData().toString().contains("SENSITIVE-RAW-VARIABLES"));
        assertFalse(((Map<?, ?>) available.getData()).containsKey("extensions"));
        assertEquals(2, ((List<?>) ((Map<?, ?>) available.getData()).get("stageVerdicts")).size());
        assertFalse(available.getData().toString().contains("SENSITIVE-RAW-VARIABLES"));
    }

    @Test
    void remoteFailuresDegradeLocallyAndNeverFabricateSummary() {
        CreditRemoteSummaryService service = new CreditRemoteSummaryService();
        RemoteRiskService risk = mock(RemoteRiskService.class);
        RemoteMallService mall = mock(RemoteMallService.class);
        ReflectionTestUtils.setField(service, "remoteRiskService", risk);
        ReflectionTestUtils.setField(service, "remoteMallService", mall);
        when(risk.getDecision(anyString(), anyString())).thenThrow(new IllegalStateException("timeout"));
        when(mall.getInstallmentOrderSummary("MALL-1")).thenThrow(new IllegalStateException("timeout"));
        CreditRemoteSummaryVo riskSummary = service.riskSummary("LOAN", "LA-1");
        assertEquals("UNAVAILABLE", riskSummary.getStatus());
        assertNull(riskSummary.getData());
        assertTrue(riskSummary.getMessage().contains("暂不可用"));
        CreditRemoteSummaryVo mallSummary = service.mallSummary("MALL-1");
        assertEquals("UNAVAILABLE", mallSummary.getStatus());
        assertNull(mallSummary.getData());
        assertEquals("NOT_APPLICABLE", service.mallSummary(null).getStatus());
    }

    @Test
    void customerDetailHidesRawImagesAndVerificationPayloadUnlessSensitivePermission() {
        Mocks mocks = new Mocks();
        when(mocks.customerMapper.selectAdminById(1L)).thenAnswer(invocation -> {
            CreditCustomerVo snapshot = new CreditCustomerVo();
            snapshot.setId(1L);
            snapshot.setApplyId(100L);
            snapshot.setCustomerId(5L);
            snapshot.setCustomerName("Juan");
            snapshot.setIneFrontUrl("https://oss/secret-front");
            snapshot.setIneBackUrl("https://oss/secret-back");
            snapshot.setSelfieUrl("https://oss/secret-selfie");
            return snapshot;
        });
        when(mocks.customerInfoMapper.selectVoById(5L)).thenReturn(new com.folypay.credit.domain.vo.CustomerInfoVo());
        when(mocks.verificationMapper.selectVoList(any())).thenAnswer(invocation -> {
            CreditCustomerVerificationVo verification = new CreditCustomerVerificationVo();
            verification.setCheckType("INE");
            verification.setRawResponse("SECRET-RAW-RESPONSE");
            return List.of(verification);
        });
        CreditCustomerAdminService service = mocks.service();

        CreditCustomerAdminDetailVo detail = service.detail(1L);
        assertNull(detail.getSnapshot().getIneFrontUrl());
        assertNull(detail.getSnapshot().getIneBackUrl());
        assertNull(detail.getSnapshot().getSelfieUrl());
        assertNull(detail.getVerifications().getFirst().getRawResponse());

        CreditCustomerSensitiveVo sensitive = service.sensitiveDetail(1L, "auditor");
        assertEquals("SECRET-RAW-RESPONSE", sensitive.getVerifications().getFirst().getRawResponse());
        assertEquals("https://oss/secret-front", sensitive.getSnapshot().getIneFrontUrl());
        verify(mocks.accessLogService).record(eq("auditor"), eq("VIEW_SENSITIVE_CUSTOMER"), eq("CREDIT_CUSTOMER"),
            eq("1"), eq(true), anyString(), isNull());
    }

    @Test
    void customerDetailProjectsIdentityChannelClabeAndFinanceIncomeForVersionedSnapshots() {
        Mocks mocks = new Mocks();
        CreditCustomerVo snapshot = new CreditCustomerVo();
        snapshot.setId(2L);
        snapshot.setApplyId(100L);
        snapshot.setCustomerId(5L);
        snapshot.setCustomerNo("");
        snapshot.setRegisterChannel("");
        snapshot.setClabe("");
        when(mocks.customerMapper.selectAdminById(2L)).thenReturn(snapshot);
        CreditApply apply = new CreditApply();
        apply.setApplyId(100L);
        apply.setApplyChannel("MALL_H5");
        CreditApplyMapper applyMapper = mock(CreditApplyMapper.class);
        when(applyMapper.selectById(100L)).thenReturn(apply);
        CreditCustomerBankVo bank = new CreditCustomerBankVo();
        bank.setClabe("002115016003269411");
        bank.setBankCode("002");
        bank.setCustomerName("Juan Perez");
        when(mocks.bankMapper.selectVoList(any())).thenReturn(List.of(bank));
        CreditCustomerEmploymentVo employment = new CreditCustomerEmploymentVo();
        employment.setOccupation("Ingeniero");
        employment.setMonthlyIncome(BigDecimal.ZERO);
        when(mocks.employmentMapper.selectVoList(any())).thenReturn(List.of(employment));
        CreditCustomerFinanceVo income = new CreditCustomerFinanceVo();
        income.setFinanceType("INCOME");
        income.setAmount(new BigDecimal("12000"));
        when(mocks.financeMapper.selectVoList(any())).thenReturn(List.of(income));
        CreditCustomerAdminService service = mocks.service();
        ReflectionTestUtils.setField(service, "applyMapper", applyMapper);

        CreditCustomerAdminDetailVo detail = service.detail(2L);

        assertEquals("C5", detail.getSnapshot().getCustomerNo());
        assertEquals("MALL_H5", detail.getSnapshot().getRegisterChannel());
        assertEquals("002115016003269411", detail.getSnapshot().getClabe());
        assertEquals(0, new BigDecimal("12000").compareTo(detail.getEmployments().getFirst().getMonthlyIncome()));
        assertEquals("Juan Perez", detail.getBanks().getFirst().getCustomerName());
        assertEquals("002", detail.getBanks().getFirst().getBankCode());
    }

    @Test
    void customerSensitiveSearchWithoutPermissionIsRejectedAndAudited() {
        Mocks mocks = new Mocks();
        when(mocks.permissionService.hasAny("credit:customer:sensitive")).thenReturn(false);
        CreditCustomerBo bo = new CreditCustomerBo();
        bo.setCurp("CURP123");
        assertThrows(ServiceException.class, () -> mocks.service().page(bo, new com.folypay.common.mybatis.core.page.PageQuery()));
        verify(mocks.accessLogService).record(anyString(), eq("SENSITIVE_SEARCH_DENIED"), eq("CREDIT_CUSTOMER"),
            eq("-"), eq(false), anyString(), isNull());
        verify(mocks.customerMapper, never()).selectAdminPage(any(), any());
    }

    @Test
    void grantNormalApproveRejectsRiskSuggestionOverrideAndOverrideRequestOnlyCreatesReview() {
        CreditApplyMapper applyMapper = mock(CreditApplyMapper.class);
        CreditAdminCommandExecutor executor = mock(CreditAdminCommandExecutor.class);
        CreditGrantAdminService service = new CreditGrantAdminService(applyMapper, mock(com.folypay.credit.mapper.CreditContractMapper.class),
            mock(com.folypay.credit.mapper.CreditLineMapper.class), mock(com.folypay.credit.mapper.ApproveLogMapper.class),
            mock(ICreditApplyService.class), executor, mock(CreditAdminReviewService.class),
            mock(CreditRemoteSummaryService.class), jsonMapper);
        CreditApplyVo apply = new CreditApplyVo();
        apply.setApplyId(20L);
        apply.setBizStatus("APPLYING");
        apply.setRiskSuggestAmount(new BigDecimal("1000"));
        apply.setRiskSuggestTerm(6);
        apply.setRiskSuggestRate(new BigDecimal("0.12"));
        apply.setUpdateTime(LocalDateTime.of(2026, 12, 20, 10, 0));
        when(applyMapper.selectAdminById(20L)).thenReturn(apply);
        when(executor.execute(anyString(), anyString(), anyLong(), anyString(), any(), any()))
            .thenAnswer(invocation -> ((Supplier<?>) invocation.getArgument(5)).get());
        CreditGrantCommandBo command = new CreditGrantCommandBo();
        command.setRequestId("GRANT-1");
        command.setExpectedVersion(apply.getUpdateTime().toString());
        command.setApproveAmount(new BigDecimal("1500"));
        command.setOpinion("人工提高额度");
        assertThrows(ServiceException.class, () -> service.approve(20L, command, "alice"));
        verify(executor).execute(eq("GRANT-1"), eq("GRANT_APPROVE"), eq(20L), eq("alice"), any(), any());

        CreditAdminReviewService reviewService = mock(CreditAdminReviewService.class);
        CreditAdminReviewVo review = new CreditAdminReviewVo();
        review.setReviewId(3L);
        review.setStatus("PENDING");
        CreditApplyMapper secondApplyMapper = mock(CreditApplyMapper.class);
        when(secondApplyMapper.selectAdminById(20L)).thenReturn(apply);
        when(reviewService.request(eq("GRANT-2"), eq("GRANT_MANUAL_OVERRIDE"), eq(20L), eq("alice"), any(),
            eq(apply.getUpdateTime().toString()), eq("合规复审"), any(Runnable.class))).thenReturn(review);
        CreditGrantAdminService second = new CreditGrantAdminService(secondApplyMapper,
            mock(com.folypay.credit.mapper.CreditContractMapper.class), mock(com.folypay.credit.mapper.CreditLineMapper.class),
            mock(com.folypay.credit.mapper.ApproveLogMapper.class), mock(ICreditApplyService.class),
            mock(CreditAdminCommandExecutor.class), reviewService, mock(CreditRemoteSummaryService.class), jsonMapper);
        CreditGrantCommandBo override = new CreditGrantCommandBo();
        override.setRequestId("GRANT-2");
        override.setExpectedVersion(apply.getUpdateTime().toString());
        override.setApproveAmount(new BigDecimal("1500"));
        override.setAdjustReason("合规复审");
        override.setOpinion("同意调整");
        CreditAdminReviewVo requested = second.requestOverride(20L, override, "alice");
        assertEquals(3L, requested.getReviewId());
        verify(reviewService).request(anyString(), eq("GRANT_MANUAL_OVERRIDE"), eq(20L), eq("alice"), any(),
            anyString(), eq("合规复审"), any(Runnable.class));
    }

    @Test
    void auditTimelineHasEmptyEventsForNoRecordAndDoesNotSynthesizeNodes() {
        CreditApplyMapper applyMapper = mock(CreditApplyMapper.class);
        CreditApplyVo apply = new CreditApplyVo();
        apply.setApplyId(20L);
        apply.setApplyNo("CA-20");
        apply.setCustomerId(7L);
        apply.setBizStatus("APPLYING");
        when(applyMapper.selectAdminById(20L)).thenReturn(apply);
        CreditAuditAdminService service = new CreditAuditAdminService(
            applyMapper, mock(com.folypay.credit.mapper.CreditContractMapper.class),
            mock(com.folypay.credit.mapper.CreditLineMapper.class), mock(com.folypay.credit.mapper.CreditLineLogMapper.class),
            mock(com.folypay.credit.mapper.LoanApplyMapper.class), mock(com.folypay.credit.mapper.LoanContractMapper.class),
            mock(com.folypay.credit.mapper.RepayScheduleMapper.class), mock(com.folypay.credit.mapper.RepayApplyMapper.class),
            mock(com.folypay.credit.mapper.RepayRecordMapper.class), mock(com.folypay.credit.mapper.CreditPaymentOrderMapper.class),
            mock(com.folypay.credit.mapper.CollectionRecordMapper.class), mock(com.folypay.credit.mapper.FlowNodeLogMapper.class),
            mock(com.folypay.credit.mapper.ApproveLogMapper.class), mock(com.folypay.credit.mapper.BizStatusLogMapper.class),
            mock(com.folypay.credit.mapper.CreditOutboxEventMapper.class), mock(CreditAdminReviewService.class),
            mock(CreditRemoteSummaryService.class), mock(CreditAdminAccessLogService.class),
            mock(com.folypay.credit.service.ICreditRiskActionService.class));
        CreditAuditTimelineVo timeline = service.timeline("CREDIT", 20L);
        assertTrue(timeline.getEvents().isEmpty());
        assertTrue(timeline.getSourceCounts().isEmpty());
        assertEquals("CREDIT", timeline.getBusinessType());
    }

    private final class Mocks {
        final CreditCustomerMapper customerMapper = mock(CreditCustomerMapper.class);
        final CustomerInfoMapper customerInfoMapper = mock(CustomerInfoMapper.class);
        final CreditCustomerAddressMapper addressMapper = mock(CreditCustomerAddressMapper.class);
        final CreditCustomerEmploymentMapper employmentMapper = mock(CreditCustomerEmploymentMapper.class);
        final CreditCustomerBankMapper bankMapper = mock(CreditCustomerBankMapper.class);
        final CreditCustomerContactMapper contactMapper = mock(CreditCustomerContactMapper.class);
        final CreditCustomerGuarantorMapper guarantorMapper = mock(CreditCustomerGuarantorMapper.class);
        final CreditCustomerConsentMapper consentMapper = mock(CreditCustomerConsentMapper.class);
        final CreditCustomerVerificationMapper verificationMapper = mock(CreditCustomerVerificationMapper.class);
        final CreditCustomerFinanceMapper financeMapper = mock(CreditCustomerFinanceMapper.class);
        final CreditCustomerBuroMapper buroMapper = mock(CreditCustomerBuroMapper.class);
        final CreditCustomerDocumentMapper documentMapper = mock(CreditCustomerDocumentMapper.class);
        final CreditCustomerDeviceMapper deviceMapper = mock(CreditCustomerDeviceMapper.class);
        final CreditAdminPermissionService permissionService = mock(CreditAdminPermissionService.class);
        final CreditAdminAccessLogService accessLogService = mock(CreditAdminAccessLogService.class);

        CreditCustomerAdminService service() {
            return new CreditCustomerAdminService(customerMapper, customerInfoMapper, addressMapper, employmentMapper,
                bankMapper, contactMapper, guarantorMapper, consentMapper, verificationMapper, financeMapper, buroMapper,
                documentMapper, deviceMapper, permissionService, accessLogService);
        }
    }
}

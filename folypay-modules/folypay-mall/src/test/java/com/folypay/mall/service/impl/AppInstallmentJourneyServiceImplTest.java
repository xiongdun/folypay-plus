package com.folypay.mall.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.credit.api.domain.RemoteContractContentVo;
import com.folypay.credit.api.domain.RemoteCreditActionVo;
import com.folypay.credit.api.domain.RemoteCreditBehaviorReceiptVo;
import com.folypay.credit.api.domain.RemoteCreditBehaviorReportBo;
import com.folypay.credit.api.domain.RemoteCreditDeviceReportBo;
import com.folypay.credit.api.domain.RemoteCreditDeviceReportResult;
import com.folypay.credit.api.domain.RemoteCreditGrantStateVo;
import com.folypay.credit.api.domain.RemoteCreditJourneyVo;
import com.folypay.credit.api.domain.RemoteIdentityVerificationBo;
import com.folypay.credit.api.domain.RemoteIdentityVerificationVo;
import com.folypay.credit.api.domain.RemoteInstallmentConsentRevokeBo;
import com.folypay.credit.api.domain.RemoteInstallmentContractRevisionBo;
import com.folypay.credit.api.domain.RemoteInstallmentContractSignBo;
import com.folypay.credit.api.domain.RemoteInstallmentPaymentBo;
import com.folypay.credit.api.domain.RemoteInstallmentPaymentVo;
import com.folypay.credit.api.domain.RemoteInstallmentPlanConfirmBo;
import com.folypay.credit.api.domain.RemoteInstallmentPlanVo;
import com.folypay.credit.api.domain.RemoteInstallmentSupplementSubmitBo;
import com.folypay.credit.api.domain.RemoteInstallmentSupplementVo;
import com.folypay.credit.api.domain.RemoteRepayPlanVo;
import com.folypay.credit.api.domain.RemoteRepayScheduleVo;
import com.folypay.credit.api.domain.apply.DeviceInfo;
import com.folypay.mall.api.domain.RemoteInstallmentLoanSettledBo;
import com.folypay.mall.config.properties.MallInstallmentProperties;
import com.folypay.mall.core.MallTime;
import com.folypay.mall.credit.MallCreditService;
import com.folypay.mall.domain.MallInstallmentSubmission;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.bo.AppCreditBehaviorReportBo;
import com.folypay.mall.domain.bo.AppCreditDeviceReportBo;
import com.folypay.mall.domain.bo.AppIdentityVerificationStartBo;
import com.folypay.mall.domain.bo.AppInstallmentConsentRevokeBo;
import com.folypay.mall.domain.bo.AppInstallmentContractReviseBo;
import com.folypay.mall.domain.bo.AppInstallmentContractSignBo;
import com.folypay.mall.domain.bo.AppInstallmentPaymentBo;
import com.folypay.mall.domain.bo.AppInstallmentPlanConfirmBo;
import com.folypay.mall.domain.bo.AppInstallmentSupplementSubmitBo;
import com.folypay.mall.domain.bo.AppSupplementEvidenceBo;
import com.folypay.mall.domain.vo.AppContractContentVo;
import com.folypay.mall.domain.vo.AppIdentityVerificationVo;
import com.folypay.mall.domain.vo.AppInstallmentActionVo;
import com.folypay.mall.domain.vo.AppInstallmentJourneyVo;
import com.folypay.mall.domain.vo.AppInstallmentPaymentVo;
import com.folypay.mall.domain.vo.AppInstallmentListItemVo;
import com.folypay.mall.domain.vo.AppRepayPlanVo;
import com.folypay.mall.enums.InstallmentSubmissionStatusEnum;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.enums.PayTypeEnum;
import com.folypay.mall.mapper.MallInstallmentDraftMapper;
import com.folypay.mall.mapper.MallInstallmentSubmissionMapper;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.purchase.domain.MallPurchaseProcess;
import com.folypay.mall.purchase.mapper.MallPurchaseProcessMapper;
import com.folypay.mall.service.IMallOrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AppInstallmentJourneyServiceImplTest {

    @Mock
    private AppInstallmentOrderAccess orderAccess;
    @Mock
    private MallInstallmentSubmissionMapper submissionMapper;
    @Mock
    private MallInstallmentDraftMapper draftMapper;
    @Mock
    private MallOrderMapper orderMapper;
    @Mock
    private MallPurchaseProcessMapper processMapper;
    @Mock
    private MallCreditService mallCreditService;
    @Mock
    private IMallOrderService orderService;
    @Spy
    private MallInstallmentProperties installmentProperties = new MallInstallmentProperties();
    @InjectMocks
    @Spy
    private AppInstallmentJourneyServiceImpl journeyService;

    @BeforeEach
    void setUp() {
        installmentProperties.getJourney().setEnabled(true);
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(
            new org.apache.ibatis.builder.MapperBuilderAssistant(new MybatisConfiguration(), ""), MallOrder.class);
        lenient().doReturn(7L).when(journeyService).currentUserId();
        lenient().when(submissionMapper.selectList(any())).thenReturn(List.of());
    }

    @Test
    void reportDeviceForwardsOwnedInstallmentContextToCredit() {
        MallOrder order = order(OrderStatusEnum.PENDING_CREDIT.getCode());
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        AppCreditDeviceReportBo bo = new AppCreditDeviceReportBo();
        DeviceInfo device = new DeviceInfo();
        device.setDeviceId("H5-DEVICE");
        bo.setDevice(device);
        RemoteCreditDeviceReportResult result = new RemoteCreditDeviceReportResult();
        result.setAccepted(true);
        when(mallCreditService.reportCreditDevice(any())).thenReturn(result);

        assertSame(result, journeyService.reportDevice("MO1", bo));

        ArgumentCaptor<RemoteCreditDeviceReportBo> captor =
            ArgumentCaptor.forClass(RemoteCreditDeviceReportBo.class);
        verify(mallCreditService).reportCreditDevice(captor.capture());
        assertEquals("MO1", captor.getValue().getMallOrderNo());
        assertEquals("CA1", captor.getValue().getCreditApplyNo());
        assertEquals(7L, captor.getValue().getCustomerUserId());
        assertEquals("H5-DEVICE", captor.getValue().getDevice().getDeviceId());
    }

    @Test
    void reportBehaviorRejectsCrossCustomerBeforeCallingCredit() {
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenThrow(new ServiceException("订单不存在"));
        AppCreditBehaviorReportBo bo = new AppCreditBehaviorReportBo();
        bo.setBatchNo("BATCH-1");
        var event = new com.folypay.credit.api.domain.RemoteCreditBehaviorEventItemBo();
        event.setEventNo("EVT-1");
        event.setEventType("PAGE_ENTER");
        event.setEventTime(LocalDateTime.now());
        bo.setEvents(List.of(event));

        assertThrows(ServiceException.class, () -> journeyService.reportBehaviorEvents("MO1", bo));
        verify(mallCreditService, never()).reportCreditBehaviorEvents(any());
    }

    @Test
    void reportBehaviorForwardsOwnedInstallmentBatchWithoutClientIdentity() {
        MallOrder order = order(OrderStatusEnum.PENDING_CREDIT.getCode());
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        AppCreditBehaviorReportBo bo = new AppCreditBehaviorReportBo();
        bo.setBatchNo("BATCH-1");
        bo.setSessionId("SESSION-1");
        bo.setSourcePlatform("H5");
        bo.setDeviceId("RAW-DEVICE");
        var event = new com.folypay.credit.api.domain.RemoteCreditBehaviorEventItemBo();
        event.setEventNo("EVT-1");
        event.setEventType("PAGE_ENTER");
        event.setEventTime(LocalDateTime.now());
        bo.setEvents(List.of(event));
        RemoteCreditBehaviorReceiptVo result = new RemoteCreditBehaviorReceiptVo();
        result.setAccepted(true);
        when(mallCreditService.reportCreditBehaviorEvents(any())).thenReturn(result);

        assertSame(result, journeyService.reportBehaviorEvents("MO1", bo));

        ArgumentCaptor<RemoteCreditBehaviorReportBo> captor =
            ArgumentCaptor.forClass(RemoteCreditBehaviorReportBo.class);
        verify(mallCreditService).reportCreditBehaviorEvents(captor.capture());
        assertEquals("MO1", captor.getValue().getMallOrderNo());
        assertEquals("CA1", captor.getValue().getCreditApplyNo());
        assertEquals(7L, captor.getValue().getCustomerUserId());
        assertEquals("BATCH-1", captor.getValue().getBatchNo());
    }

    @Test
    void journeyRejectsCrossCustomerBeforeCallingCredit() {
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenThrow(new ServiceException("订单不存在"));

        assertThrows(ServiceException.class, () -> journeyService.getJourney("MO1"));
        verify(mallCreditService, never()).queryInstallmentJourney(any(), any());
    }

    @Test
    void creditUnavailableReturnsDegradedUnknownWithoutFabricatedProgress() {
        MallOrder order = order(OrderStatusEnum.PENDING_CREDIT.getCode());
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        when(mallCreditService.queryInstallmentJourney(order, 7L)).thenThrow(new IllegalStateException("timeout"));

        AppInstallmentJourneyVo result = journeyService.getJourney("MO1");

        assertEquals("DEGRADED", result.getCreditAvailability());
        assertEquals("UNKNOWN", result.getCurrentStep());
        assertEquals("UNKNOWN", result.getRiskStatus());
        assertEquals(List.of("RETRY_QUERY"), result.getAllowedActions());
        assertEquals("MO1", result.getMallOrderNo());
        assertEquals("CA1", result.getCreditApplyNo());
        assertNotNull(result.getQueriedAt());
    }

    @Test
    void automaticOrderCreditDoesNotSkipFormalProfileSubmission() {
        MallOrder order = order(OrderStatusEnum.PENDING_CREDIT.getCode());
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        when(mallCreditService.queryInstallmentJourney(order, 7L)).thenReturn(credit("IDENTITY"));

        AppInstallmentJourneyVo result = journeyService.getJourney("MO1");

        assertEquals("DRAFT", result.getCurrentStep());
        assertEquals("DRAFT", result.getProgressStage());
        assertEquals(List.of("SAVE_DRAFT", "SUBMIT_PROFILE"), result.getAllowedActions());
    }

    @Test
    void legacyJourneyProjectsDisplayStagesWithoutChangingActionSteps() {
        MallOrder order = order(OrderStatusEnum.PENDING_CREDIT.getCode());
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        when(submissionMapper.selectList(any())).thenReturn(List.of(submission("ACCEPTED")));
        Map<String, String> expected = Map.of(
            "IDENTITY", "IDENTITY",
            "SUPPLEMENT", "RISK",
            "PLAN", "PLAN",
            "CONTRACT", "CONTRACT",
            "DOWN_PAYMENT", "DOWN_PAYMENT",
            "DELIVERY", "DELIVERY",
            "DISBURSEMENT", "DELIVERY");

        expected.forEach((currentStep, progressStage) -> {
            when(mallCreditService.queryInstallmentJourney(order, 7L)).thenReturn(credit(currentStep));

            AppInstallmentJourneyVo result = journeyService.getJourney("MO1");

            assertEquals(currentStep, result.getCurrentStep());
            assertEquals(progressStage, result.getProgressStage());
        });

        when(mallCreditService.queryInstallmentJourney(order, 7L)).thenReturn(credit("REPAYMENT"));
        AppInstallmentJourneyVo terminal = journeyService.getJourney("MO1");
        assertEquals("REPAYMENT", terminal.getCurrentStep());
        assertEquals("RESULT", terminal.getProgressStage());
    }

    @Test
    void disabledJourneyRemovesNewSubmissionActionButKeepsExistingDraftRecovery() {
        MallOrder order = order(OrderStatusEnum.PENDING_CREDIT.getCode());
        installmentProperties.getJourney().setEnabled(false);
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        when(mallCreditService.queryInstallmentJourney(order, 7L)).thenReturn(credit("IDENTITY"));

        assertTrue(journeyService.getJourney("MO1").getAllowedActions().isEmpty());
        when(draftMapper.exists(any())).thenReturn(true);
        assertEquals(List.of("SAVE_DRAFT"), journeyService.getJourney("MO1").getAllowedActions());
    }

    @Test
    void acceptedSubmissionUsesCreditFactsAndReturnsSupplementAndIds() {
        MallOrder order = order(OrderStatusEnum.PENDING_CREDIT.getCode());
        order.setLoanRequestId("LR1");
        order.setBillNo("B1");
        MallInstallmentSubmission submission = submission("ACCEPTED");
        RemoteCreditJourneyVo credit = credit("SUPPLEMENT");
        credit.setRiskStatus("SUPPLEMENT");
        credit.setRequiredVerificationTypes(List.of("OCR", "LIVENESS"));
        credit.setRequiredSupplements(List.of(
            supplement("INCOME", MallTime.now().plusHours(2), "WAITING_SUPPLEMENT"),
            supplement("IDENTITY", MallTime.now().plusHours(2), "WAITING_SUPPLEMENT")));
        credit.setVersion(9);
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        when(submissionMapper.selectList(any())).thenReturn(List.of(submission));
        when(mallCreditService.queryInstallmentJourney(order, 7L)).thenReturn(credit);

        AppInstallmentJourneyVo result = journeyService.getJourney("MO1");

        assertEquals("AVAILABLE", result.getCreditAvailability());
        assertEquals("SUPPLEMENT", result.getCurrentStep());
        assertEquals(List.of("INCOME", "IDENTITY"), result.getRequiredSupplements().stream()
            .map(com.folypay.mall.domain.vo.AppInstallmentSupplementVo::getItemCode).toList());
        assertFalse(result.getRequiredSupplements().getFirst().getExpired());
        assertEquals("WAITING_SUPPLEMENT", result.getRequiredSupplements().getFirst().getStatus());
        assertNotNull(result.getRequiredSupplements().getFirst().getDueTime());
        assertEquals("LR1", result.getLoanRequestId());
        assertEquals("B1", result.getBillNo());
        assertEquals("REQ1", result.getSubmissionRequestId());
        assertEquals(9L, result.getVersion());
    }

    @Test
    void supplementDeadlineComputesExpiredAndNoDeadlineDoesNotDisable() {
        MallOrder order = order(OrderStatusEnum.PENDING_CREDIT.getCode());
        RemoteCreditJourneyVo credit = credit("SUPPLEMENT");
        credit.setRiskStatus("SUPPLEMENT");
        credit.setRequiredSupplements(List.of(
            supplement("INCOME", MallTime.now().minusMinutes(1), "WAITING_SUPPLEMENT"),
            supplement("IDENTITY", null, "WAITING_SUPPLEMENT")));
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        when(submissionMapper.selectList(any())).thenReturn(List.of(submission("ACCEPTED")));
        when(mallCreditService.queryInstallmentJourney(order, 7L)).thenReturn(credit);

        AppInstallmentJourneyVo result = journeyService.getJourney("MO1");

        assertTrue(result.getRequiredSupplements().get(0).getExpired());
        assertFalse(result.getRequiredSupplements().get(1).getExpired());
        assertNull(result.getRequiredSupplements().get(1).getDueTime());
        assertEquals("WAITING_SUPPLEMENT", result.getRequiredSupplements().get(1).getStatus());
    }

    @Test
    void conflictingCreditApplyNoIsDegradedInsteadOfUsingRemoteState() {
        MallOrder order = order(OrderStatusEnum.PENDING_CREDIT.getCode());
        RemoteCreditJourneyVo credit = credit("PLAN");
        credit.setCreditApplyNo("OTHER");
        credit.setRequiredSupplements(List.of(
            supplement("OLD_APPLICATION_INCOME", MallTime.now().plusHours(1), "WAITING_SUPPLEMENT")));
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        when(mallCreditService.queryInstallmentJourney(order, 7L)).thenReturn(credit);

        AppInstallmentJourneyVo result = journeyService.getJourney("MO1");

        assertEquals("DEGRADED", result.getCreditAvailability());
        assertEquals("UNKNOWN", result.getCurrentStep());
        assertTrue(result.getRequiredSupplements().isEmpty());
    }

    @Test
    void localDisbursementFactWinsOverEarlierCreditCompletedStep() {
        MallOrder order = order(OrderStatusEnum.DISBURSING.getCode());
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        when(mallCreditService.queryInstallmentJourney(order, 7L)).thenReturn(credit("COMPLETED"));

        AppInstallmentJourneyVo result = journeyService.getJourney("MO1");

        assertEquals("DISBURSEMENT", result.getCurrentStep());
        assertEquals(List.of("QUERY_LOAN"), result.getAllowedActions());
    }

    @Test
    void identityStartUsesServerOwnershipAndControlledResourceFields() {
        MallOrder order = order(OrderStatusEnum.PENDING_CREDIT.getCode());
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        AppIdentityVerificationStartBo bo = new AppIdentityVerificationStartBo();
        bo.setVerificationRequestId("VR1");
        bo.setVerificationType("OCR");
        bo.setEvidenceResourceRef("oss://customer/ine-front");
        bo.setEvidenceSha256("a".repeat(64));
        bo.setDocumentHash("b".repeat(64));
        when(mallCreditService.startIdentityVerification(any())).thenAnswer(invocation -> {
            RemoteIdentityVerificationBo request = invocation.getArgument(0);
            return identity(request.getVerificationRequestId(), request.getMallOrderNo(), request.getCreditApplyNo());
        });

        AppIdentityVerificationVo result = journeyService.startIdentity("MO1", bo);

        ArgumentCaptor<RemoteIdentityVerificationBo> captor = ArgumentCaptor.forClass(RemoteIdentityVerificationBo.class);
        verify(mallCreditService).startIdentityVerification(captor.capture());
        assertEquals(7L, captor.getValue().getCustomerId());
        assertEquals("CA1", captor.getValue().getCreditApplyNo());
        assertEquals("MO1", captor.getValue().getMallOrderNo());
        assertEquals("VR1", result.getVerificationRequestId());
        assertEquals("PROCESSING", result.getStatus());
    }

    @Test
    void assistedVersionedIdentityUsesCreditCustomerIdFromGrantState() {
        MallOrder order = order(OrderStatusEnum.PENDING_CREDIT.getCode());
        order.setSource("STORE_ASSISTED");
        order.setPurchaseProcessId(null);
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        RemoteCreditGrantStateVo state = new RemoteCreditGrantStateVo();
        state.setCustomerUserId(7L);
        state.setMallOrderNo("MO1");
        state.setCreditCustomerId(900L);
        when(mallCreditService.getCreditGrantState("MO1", 7L)).thenReturn(state);
        AppIdentityVerificationStartBo bo = new AppIdentityVerificationStartBo();
        bo.setVerificationRequestId("VR1");
        bo.setVerificationType("OCR");
        bo.setEvidenceResourceRef("oss://credit/identity/100/MO1/front.enc");
        bo.setEvidenceSha256("a".repeat(64));
        bo.setDocumentHash("b".repeat(64));
        when(mallCreditService.startIdentityVerification(any())).thenAnswer(invocation -> {
            RemoteIdentityVerificationBo request = invocation.getArgument(0);
            RemoteIdentityVerificationVo result = identity(request.getVerificationRequestId(),
                request.getMallOrderNo(), request.getCreditApplyNo());
            result.setCustomerId(request.getCustomerId());
            return result;
        });

        journeyService.startIdentity("MO1", bo);

        ArgumentCaptor<RemoteIdentityVerificationBo> captor = ArgumentCaptor.forClass(RemoteIdentityVerificationBo.class);
        verify(mallCreditService).startIdentityVerification(captor.capture());
        assertEquals(900L, captor.getValue().getCustomerId());
    }

    @Test
    void supplementSubmitUsesCreditCommandAndReturnsReassessmentIds() {
        MallOrder order = order(OrderStatusEnum.PENDING_CREDIT.getCode());
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        RemoteCreditActionVo receipt = action("SUP1", "SUCCESS", null);
        receipt.setRiskDecisionId(100L);
        receipt.setReassessmentDecisionId(200L);
        receipt.setReassessmentRequestId("SR-stable");
        receipt.setItemCode("INCOME");
        receipt.setRiskResult("PASS");
        receipt.setReviewStatus("CLOSED");
        when(mallCreditService.submitInstallmentSupplement(any())).thenReturn(receipt);

        AppInstallmentActionVo result = journeyService.submitSupplement("MO1", supplementBo());

        ArgumentCaptor<RemoteInstallmentSupplementSubmitBo> captor =
            ArgumentCaptor.forClass(RemoteInstallmentSupplementSubmitBo.class);
        verify(mallCreditService).submitInstallmentSupplement(captor.capture());
        assertEquals("SUP1", captor.getValue().getRequestId());
        assertEquals("MO1", captor.getValue().getMallOrderNo());
        assertEquals("CA1", captor.getValue().getCreditApplyNo());
        assertEquals(7L, captor.getValue().getCustomerId());
        assertEquals("INCOME", captor.getValue().getItemCode());
        assertEquals(1, captor.getValue().getEvidenceRefs().size());
        assertEquals("oss://credit/supplement/7/MO1/income.enc",
            captor.getValue().getEvidenceRefs().getFirst().getEvidenceResourceRef());
        assertEquals(200L, result.getReassessmentDecisionId());
        assertEquals("SR-stable", result.getReassessmentRequestId());
        assertEquals("PASS", result.getRiskResult());
        assertEquals("CLOSED", result.getReviewStatus());
    }

    @Test
    void supplementQueryUsesOriginalRequestWithoutResubmittingEvidence() {
        MallOrder order = order(OrderStatusEnum.PENDING_CREDIT.getCode());
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        when(mallCreditService.getInstallmentSupplement("MO1", "CA1", 7L, "SUP1"))
            .thenReturn(action("SUP1", "PROCESSING", null));

        AppInstallmentActionVo result = journeyService.getSupplement("MO1", "SUP1");

        assertEquals("PROCESSING", result.getStatus());
        verify(mallCreditService).getInstallmentSupplement("MO1", "CA1", 7L, "SUP1");
        verify(mallCreditService, never()).submitInstallmentSupplement(any());
    }

    @Test
    void emptySupplementAndCrossCustomerAreRejectedBeforeCredit() {
        MallOrder order = order(OrderStatusEnum.PENDING_CREDIT.getCode());
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        AppInstallmentSupplementSubmitBo empty = supplementBo();
        empty.setContent(Map.of());
        empty.setEvidenceRefs(List.of());
        assertThrows(ServiceException.class, () -> journeyService.submitSupplement("MO1", empty));

        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenThrow(new ServiceException("订单不存在"));
        assertThrows(ServiceException.class, () -> journeyService.submitSupplement("MO1", supplementBo()));
        verify(mallCreditService, never()).submitInstallmentSupplement(any());
    }

    @Test
    void planExpiredReceiptIsReturnedAsRejectedWithoutLocalMutation() {
        MallOrder order = order(OrderStatusEnum.CREDIT_APPROVED.getCode());
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        AppInstallmentPlanConfirmBo bo = new AppInstallmentPlanConfirmBo();
        bo.setConfirmationRequestId("PC1");
        bo.setPlanId("P1");
        bo.setPlanVersion(2);
        RemoteCreditActionVo remote = action("PC1", "REJECTED", "PLAN_EXPIRED");
        when(mallCreditService.confirmInstallmentPlan(any())).thenReturn(remote);

        AppInstallmentActionVo result = journeyService.confirmPlan("MO1", bo);

        ArgumentCaptor<RemoteInstallmentPlanConfirmBo> captor = ArgumentCaptor.forClass(RemoteInstallmentPlanConfirmBo.class);
        verify(mallCreditService).confirmInstallmentPlan(captor.capture());
        assertEquals("CA1", captor.getValue().getCreditApplyNo());
        assertEquals(7L, captor.getValue().getCustomerId());
        assertEquals("P1", captor.getValue().getPlanId());
        assertEquals(2, captor.getValue().getPlanVersion());
        assertEquals("REJECTED", result.getStatus());
        assertEquals("PLAN_EXPIRED", result.getReason());
    }

    @Test
    void contractSignKeepsContractVersionAndStableRequestId() {
        MallOrder order = order(OrderStatusEnum.CREDIT_APPROVED.getCode());
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        AppInstallmentContractSignBo bo = new AppInstallmentContractSignBo();
        bo.setSignRequestId("SR1");
        bo.setContractId(99L);
        bo.setContractVersion(3);
        bo.setEvidenceResourceRef("oss://credit/contract/sign-evidence");
        bo.setEvidenceSha256("c".repeat(64));
        when(mallCreditService.signInstallmentContract(any())).thenReturn(action("SR1", "SUCCESS", null));

        AppInstallmentActionVo result = journeyService.signContract("MO1", bo);

        ArgumentCaptor<RemoteInstallmentContractSignBo> captor = ArgumentCaptor.forClass(RemoteInstallmentContractSignBo.class);
        verify(mallCreditService).signInstallmentContract(captor.capture());
        assertEquals("MO1", captor.getValue().getMallOrderNo());
        assertEquals("CA1", captor.getValue().getCreditApplyNo());
        assertEquals(7L, captor.getValue().getCustomerId());
        assertEquals(99L, captor.getValue().getContractId());
        assertEquals(3, captor.getValue().getContractVersion());
        assertEquals("SUCCESS", result.getStatus());
    }

    @Test
    void contractRevisionUsesOwnershipCurrentVersionAndStableRequestId() {
        MallOrder order = order(OrderStatusEnum.CREDIT_APPROVED.getCode());
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        AppInstallmentContractReviseBo bo = revisionBo();
        when(mallCreditService.requestInstallmentContractRevision(any())).thenReturn(revisionReceipt());

        AppInstallmentActionVo result = journeyService.reviseContract("MO1", bo);

        ArgumentCaptor<RemoteInstallmentContractRevisionBo> captor =
            ArgumentCaptor.forClass(RemoteInstallmentContractRevisionBo.class);
        verify(mallCreditService).requestInstallmentContractRevision(captor.capture());
        assertEquals("REV1", captor.getValue().getRevisionRequestId());
        assertEquals("MO1", captor.getValue().getMallOrderNo());
        assertEquals("CA1", captor.getValue().getCreditApplyNo());
        assertEquals(7L, captor.getValue().getCustomerId());
        assertEquals(99L, captor.getValue().getContractId());
        assertEquals(3, captor.getValue().getContractVersion());
        assertEquals("客户信息依法更正", captor.getValue().getReason());
        assertEquals("oss://credit/contract/revision-evidence", captor.getValue().getEvidenceResourceRef());
        assertEquals("REVISION_PENDING", result.getStatus());
        assertEquals(99L, result.getContractId());
        assertEquals(3, result.getPreviousContractVersion());
        assertEquals(4, result.getContractVersion());
        assertEquals("oss://credit/contract/original", result.getContentResourceRef());
    }

    @Test
    void staleContractRevisionReceiptRemainsRejectedWithoutFakeSuccess() {
        MallOrder order = order(OrderStatusEnum.CREDIT_APPROVED.getCode());
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        when(mallCreditService.requestInstallmentContractRevision(any()))
            .thenReturn(action("REV1", "REJECTED", "CONTRACT_VERSION_CONFLICT"));

        AppInstallmentActionVo result = journeyService.reviseContract("MO1", revisionBo());

        assertEquals("REJECTED", result.getStatus());
        assertEquals("CONTRACT_VERSION_CONFLICT", result.getReason());
    }

    @Test
    void revisionEvidenceReferenceAndHashMustBeProvidedTogether() {
        MallOrder order = order(OrderStatusEnum.CREDIT_APPROVED.getCode());
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        AppInstallmentContractReviseBo bo = revisionBo();
        bo.setEvidenceSha256(null);

        assertThrows(ServiceException.class, () -> journeyService.reviseContract("MO1", bo));
        verify(mallCreditService, never()).requestInstallmentContractRevision(any());
    }

    @Test
    void signedCreditBeforeDeliveryOffersControlledRevisionAction() {
        MallOrder order = order(OrderStatusEnum.CREDIT_APPROVED.getCode());
        RemoteCreditJourneyVo credit = credit("COMPLETED");
        credit.setContractId(99L);
        credit.setContractVersion(3);
        credit.setSignedTime(MallTime.now());
        credit.setEvidenceResourceRef("oss://contract/signed-evidence");
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        when(submissionMapper.selectList(any())).thenReturn(List.of(submission("ACCEPTED")));
        when(mallCreditService.queryInstallmentJourney(order, 7L)).thenReturn(credit);

        AppInstallmentJourneyVo result = journeyService.getJourney("MO1");

        assertEquals("DELIVERY", result.getCurrentStep());
        assertEquals(List.of("VIEW_ORDER", "REVISE_CONTRACT"), result.getAllowedActions());
    }

    @Test
    void journeyAfterControlledRevisionRequiresPlanThenAllowsNewContractVersionSigning() {
        MallOrder order = order(OrderStatusEnum.CREDIT_APPROVED.getCode());
        RemoteCreditJourneyVo credit = credit("PLAN");
        credit.setContractStatus("REVISION_PENDING");
        credit.setContractId(99L);
        credit.setContractVersion(4);
        credit.setAllowedActions(List.of("CONFIRM_PLAN"));
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        when(submissionMapper.selectList(any())).thenReturn(List.of(submission("ACCEPTED")));
        when(mallCreditService.queryInstallmentJourney(order, 7L)).thenReturn(credit);

        AppInstallmentJourneyVo planStage = journeyService.getJourney("MO1");
        assertEquals("PLAN", planStage.getCurrentStep());
        assertEquals(List.of("CONFIRM_PLAN"), planStage.getAllowedActions());

        credit.setCurrentStep("CONTRACT");
        credit.setAllowedActions(List.of("SIGN_CONTRACT"));
        AppInstallmentJourneyVo contractStage = journeyService.getJourney("MO1");
        assertEquals("CONTRACT", contractStage.getCurrentStep());
        assertEquals("REVISION_PENDING", contractStage.getContractStatus());
        assertEquals(4, contractStage.getContractVersion());
        assertEquals(List.of("SIGN_CONTRACT"), contractStage.getAllowedActions());
    }

    @Test
    void actionResponseWithDifferentRequestIdIsRejected() {
        MallOrder order = order(OrderStatusEnum.CREDIT_APPROVED.getCode());
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        AppInstallmentPlanConfirmBo bo = new AppInstallmentPlanConfirmBo();
        bo.setConfirmationRequestId("PC1");
        bo.setPlanId("P1");
        bo.setPlanVersion(2);
        when(mallCreditService.confirmInstallmentPlan(any())).thenReturn(action("OTHER", "SUCCESS", null));

        assertThrows(ServiceException.class, () -> journeyService.confirmPlan("MO1", bo));
    }

    @Test
    void journeyExposesPlanAmountsAndControlledContractEvidence() {
        MallOrder order = order(OrderStatusEnum.PENDING_CREDIT.getCode());
        RemoteCreditJourneyVo credit = credit("CONTRACT");
        RemoteInstallmentPlanVo plan = new RemoteInstallmentPlanVo();
        plan.setPlanId("P1");
        plan.setPlanVersion(2);
        plan.setAmount(new BigDecimal("8000"));
        plan.setTerm(12);
        plan.setInterestRate(new BigDecimal("0.24"));
        plan.setFeeAmount(new BigDecimal("100"));
        plan.setTaxAmount(new BigDecimal("16"));
        plan.setTotalAmount(new BigDecimal("10116"));
        plan.setCurrency("MXN");
        plan.setRepaymentPreview(List.of(schedule()));
        credit.setAvailablePlans(List.of(plan));
        credit.setContractId(99L);
        credit.setContractVersion(3);
        credit.setContentResourceRef("oss://contract/content");
        credit.setEvidenceResourceRef("oss://contract/evidence");
        credit.setEvidenceSha256("d".repeat(64));
        credit.setSignedTime(LocalDateTime.now());
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        when(submissionMapper.selectList(any())).thenReturn(List.of(submission("ACCEPTED")));
        when(mallCreditService.queryInstallmentJourney(order, 7L)).thenReturn(credit);

        AppInstallmentJourneyVo result = journeyService.getJourney("MO1");

        assertEquals(1, result.getAvailablePlans().size());
        assertEquals(0, new BigDecimal("10116").compareTo(result.getAvailablePlans().getFirst().getTotalAmount()));
        assertEquals(12, result.getAvailablePlans().getFirst().getTerm());
        assertEquals(1, result.getAvailablePlans().getFirst().getRepaymentPreview().size());
        assertEquals("oss://contract/content", result.getContentResourceRef());
        assertEquals("oss://contract/evidence", result.getEvidenceResourceRef());
        assertEquals("d".repeat(64), result.getEvidenceSha256());
        assertEquals(99L, result.getContractId());
    }

    @Test
    void consentRevokeUsesOwnershipAndReturnsRejectedReceiptWithoutFakeSuccess() {
        MallOrder order = order(OrderStatusEnum.PENDING_CREDIT.getCode());
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        AppInstallmentConsentRevokeBo bo = new AppInstallmentConsentRevokeBo();
        bo.setRequestId("RV1");
        bo.setConsentType("CONTACT_BOOK");
        when(mallCreditService.revokeInstallmentConsent(any())).thenReturn(action("RV1", "REJECTED", "CONSENT_REQUIRED"));

        AppInstallmentActionVo result = journeyService.revokeConsent("MO1", bo);

        ArgumentCaptor<RemoteInstallmentConsentRevokeBo> captor = ArgumentCaptor.forClass(RemoteInstallmentConsentRevokeBo.class);
        verify(mallCreditService).revokeInstallmentConsent(captor.capture());
        assertEquals("MO1", captor.getValue().getMallOrderNo());
        assertEquals("CA1", captor.getValue().getCreditApplyNo());
        assertEquals(7L, captor.getValue().getCustomerId());
        assertEquals("CONTACT_BOOK", captor.getValue().getConsentType());
        assertEquals("REJECTED", result.getStatus());
        assertEquals("CONSENT_REQUIRED", result.getReason());
    }

    @Test
    void disbursingNeverMapsToRepayingAndDropsRemoteSchedules() {
        MallOrder order = order(OrderStatusEnum.DISBURSING.getCode());
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        RemoteRepayPlanVo remote = new RemoteRepayPlanVo();
        remote.setBillNo("B1");
        remote.setLoanStatus("REPAYING");
        remote.setCurrency("MXN");
        remote.setPrincipal(new BigDecimal("10999.00"));
        remote.setSchedules(List.of(schedule()));
        when(mallCreditService.getInstallmentRepaymentPlan("MO1", 7L)).thenReturn(remote);

        AppRepayPlanVo result = journeyService.getRepaymentPlan("MO1");

        assertEquals("NOT_DISBURSED", result.getLoanStatus());
        assertTrue(result.getSchedules().isEmpty());
        assertNull(result.getPrincipal());
    }

    @Test
    void repaymentPlanMapsDisbursedLoanSummary() {
        MallOrder order = order(OrderStatusEnum.REPAYING.getCode());
        order.setBillNo("B1");
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        LocalDateTime disburseTime = LocalDateTime.now().minusHours(1);
        RemoteRepayPlanVo remote = new RemoteRepayPlanVo();
        remote.setBillNo("B1");
        remote.setLoanStatus("REPAYING");
        remote.setCurrency("MXN");
        remote.setPrincipal(new BigDecimal("10999.00"));
        remote.setLoanTerm(12);
        remote.setInterestRate(new BigDecimal("0.12"));
        remote.setCatRate(new BigDecimal("0.15"));
        remote.setRepayMethod("EQUAL_INSTALLMENT");
        remote.setDisburseTime(disburseTime);
        remote.setTotalInterest(new BigDecimal("730.00"));
        remote.setTotalTax(new BigDecimal("116.80"));
        remote.setTotalAmount(new BigDecimal("11845.80"));
        remote.setSchedules(List.of(schedule()));
        when(mallCreditService.getInstallmentRepaymentPlan("MO1", 7L)).thenReturn(remote);

        AppRepayPlanVo result = journeyService.getRepaymentPlan("MO1");

        assertEquals("B1", result.getBillNo());
        assertEquals("REPAYING", result.getLoanStatus());
        assertEquals(0, new BigDecimal("10999.00").compareTo(result.getPrincipal()));
        assertEquals(12, result.getLoanTerm());
        assertEquals(0, new BigDecimal("0.12").compareTo(result.getInterestRate()));
        assertEquals(0, new BigDecimal("0.15").compareTo(result.getCatRate()));
        assertEquals("EQUAL_INSTALLMENT", result.getRepayMethod());
        assertEquals(disburseTime, result.getDisburseTime());
        assertEquals(0, new BigDecimal("730.00").compareTo(result.getTotalInterest()));
        assertEquals(0, new BigDecimal("116.80").compareTo(result.getTotalTax()));
        assertEquals(0, new BigDecimal("11845.80").compareTo(result.getTotalAmount()));
        assertEquals(1, result.getSchedules().size());
    }

    @Test
    void repaymentPlanSettledHealsMallOrderStatus() {
        MallOrder order = order(OrderStatusEnum.REPAYING.getCode());
        order.setBillNo("B1");
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        RemoteRepayPlanVo remote = new RemoteRepayPlanVo();
        remote.setBillNo("B1");
        remote.setLoanStatus("SETTLED");
        remote.setCurrency("MXN");
        remote.setSchedules(List.of(schedule()));
        when(mallCreditService.getInstallmentRepaymentPlan("MO1", 7L)).thenReturn(remote);

        AppRepayPlanVo result = journeyService.getRepaymentPlan("MO1");

        assertEquals("SETTLED", result.getLoanStatus());
        ArgumentCaptor<RemoteInstallmentLoanSettledBo> captor =
            ArgumentCaptor.forClass(RemoteInstallmentLoanSettledBo.class);
        verify(orderService).applyLoanSettled(captor.capture());
        assertEquals("MO1", captor.getValue().getOrderNo());
        assertEquals("B1", captor.getValue().getBillNo());
    }

    @Test
    void repayingOrderWithNotDisbursedCreditFactIsStateConflict() {
        MallOrder order = order(OrderStatusEnum.REPAYING.getCode());
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        RemoteRepayPlanVo remote = new RemoteRepayPlanVo();
        remote.setLoanStatus("NOT_DISBURSED");
        when(mallCreditService.getInstallmentRepaymentPlan("MO1", 7L)).thenReturn(remote);

        assertThrows(ServiceException.class, () -> journeyService.getRepaymentPlan("MO1"));
    }

    @Test
    void contractContentChecksOwnershipAndRejectsNonHttpsOrExpiredUrl() {
        MallOrder order = order(OrderStatusEnum.CREDIT_APPROVED.getCode());
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        RemoteContractContentVo remote = new RemoteContractContentVo();
        remote.setContractId(99L);
        remote.setContractVersion(3);
        remote.setDownloadUrl("http://example.invalid/permanent-contract");
        remote.setExpireTime(LocalDateTime.now().plusMinutes(5));
        when(mallCreditService.getInstallmentContractContent("MO1", 7L, 99L, 3, true)).thenReturn(remote);

        assertThrows(ServiceException.class, () -> journeyService.getContractContent("MO1", 99L, 3, true));

        remote.setDownloadUrl("https://example.invalid/signed-contract?token=short");
        remote.setExpireTime(MallTime.now().minusMinutes(1));
        assertThrows(ServiceException.class, () -> journeyService.getContractContent("MO1", 99L, 3, true));
    }

    @Test
    void contractContentReturnsControlledRefOrValidTemporaryUrl() {
        MallOrder order = order(OrderStatusEnum.CREDIT_APPROVED.getCode());
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        RemoteContractContentVo remote = new RemoteContractContentVo();
        remote.setContractId(99L);
        remote.setContractVersion(3);
        remote.setContentResourceRef("oss://contract/content");
        remote.setDownloadUrl("https://example.invalid/signed-contract?token=short");
        remote.setExpireTime(LocalDateTime.now().plusMinutes(5));
        when(mallCreditService.getInstallmentContractContent("MO1", 7L, 99L, 3, true)).thenReturn(remote);

        AppContractContentVo result = journeyService.getContractContent("MO1", 99L, 3, true);

        assertEquals("oss://contract/content", result.getContentResourceRef());
        assertEquals("https://example.invalid/signed-contract?token=short", result.getDownloadUrl());
        assertNotNull(result.getExpireTime());
    }

    @Test
    void contractContentRejectsCrossCustomerBeforeRemoteCall() {
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenThrow(new ServiceException("订单不存在"));

        assertThrows(ServiceException.class, () -> journeyService.getContractContent("MO1", 99L, 3, true));
        verify(mallCreditService, never()).getInstallmentContractContent(anyString(), any(), any(), any(), any(Boolean.class));
    }

    @Test
    void myInstallmentPageFiltersCurrentCustomerAndInstallmentOrders() {
        MallOrder order = order(OrderStatusEnum.DISBURSING.getCode());
        order.setLoanRequestId("LR1");
        Page<MallOrder> page = new Page<>(1, 10);
        page.setRecords(List.of(order));
        page.setTotal(1);
        when(orderMapper.selectPage(any(), any())).thenReturn(page);

        PageResult<AppInstallmentListItemVo> result = journeyService.queryMyPage(new PageQuery());

        ArgumentCaptor<LambdaQueryWrapper<MallOrder>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(orderMapper).selectPage(any(), captor.capture());
        captor.getValue().getSqlSegment();
        assertTrue(captor.getValue().getParamNameValuePairs().containsValue(7L),
            () -> captor.getValue().getParamNameValuePairs().toString());
        assertTrue(captor.getValue().getParamNameValuePairs().containsValue(PayTypeEnum.INSTALLMENT.getCode()),
            () -> captor.getValue().getParamNameValuePairs().toString());
        assertEquals(1, result.getTotal());
        AppInstallmentListItemVo item = result.getRows().iterator().next();
        assertEquals("MO1", item.getMallOrderNo());
        assertEquals("DISBURSING", item.getOrderStatus());
        assertEquals("LR1", item.getLoanRequestId());
        assertNull(item.getProcessNo());
    }

    @Test
    void myInstallmentPageExposesPurchaseProcessNoAndDownPaymentStatus() {
        MallOrder order = order(OrderStatusEnum.CREDIT_APPROVED.getCode());
        order.setOrderNo("MP2136031195010490369");
        order.setPurchaseProcessId(99L);
        order.setDownPaymentStatus("SUCCESS");
        Page<MallOrder> page = new Page<>(1, 10);
        page.setRecords(List.of(order));
        page.setTotal(1);
        when(orderMapper.selectPage(any(), any())).thenReturn(page);
        MallPurchaseProcess process = new MallPurchaseProcess();
        process.setProcessId(99L);
        process.setProcessNo("P1");
        when(processMapper.selectByIds(any())).thenReturn(List.of(process));

        PageResult<AppInstallmentListItemVo> result = journeyService.queryMyPage(new PageQuery());

        AppInstallmentListItemVo item = result.getRows().iterator().next();
        assertEquals("P1", item.getProcessNo());
        assertEquals("SUCCESS", item.getDownPaymentStatus());
    }

    @Test
    void purchaseFlowJourneyIdentifiesProcessWithoutCallingLegacyCredit() {
        MallOrder order = order(OrderStatusEnum.PENDING_CREDIT.getCode());
        order.setOrderNo("MP2136031195010490369");
        order.setPurchaseProcessId(99L);
        order.setDownPaymentStatus("NOT_STARTED");
        when(orderAccess.requireOwnedInstallment("MP2136031195010490369", 7L)).thenReturn(order);
        MallPurchaseProcess process = new MallPurchaseProcess();
        process.setProcessId(99L);
        process.setProcessNo("P1");
        when(processMapper.selectById(99L)).thenReturn(process);

        AppInstallmentJourneyVo result = journeyService.getJourney("MP2136031195010490369");

        assertEquals("P1", result.getProcessNo());
        assertEquals("PURCHASE_FLOW", result.getCreditAvailability());
        assertEquals("UNKNOWN", result.getCurrentStep());
        assertNull(result.getProgressStage());
        assertTrue(result.getAllowedActions().isEmpty());
        assertEquals("NOT_STARTED", result.getDownPaymentStatus());
        verify(mallCreditService, never()).queryInstallmentJourney(any(), any());
    }

    @Test
    void storeAssistedRepayingJourneyUsesPurchaseFlowWithoutLegacyCredit() {
        MallOrder order = order(OrderStatusEnum.REPAYING.getCode());
        order.setSource("STORE_ASSISTED");
        order.setPurchaseProcessId(null);
        order.setBillNo("BILL-1");
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);

        AppInstallmentJourneyVo result = journeyService.getJourney("MO1");

        assertEquals("STORE_ASSISTED", result.getSource());
        assertNull(result.getProcessNo());
        assertEquals("PURCHASE_FLOW", result.getCreditAvailability());
        assertEquals("REPAYMENT", result.getCurrentStep());
        assertEquals("RESULT", result.getProgressStage());
        assertTrue(result.getAllowedActions().containsAll(List.of(
            "VIEW_REPAYMENT", "START_REPAYMENT", "QUERY_PAYMENT", "RECOVER_PAYMENT")));
        verify(orderService).reconcileSettlement(order);
        verify(mallCreditService, never()).queryInstallmentJourney(any(), any());
    }

    @Test
    void storeAssistedCompletedJourneyExposesRepaymentViewOnly() {
        MallOrder order = order(OrderStatusEnum.COMPLETED.getCode());
        order.setSource("STORE_ASSISTED");
        order.setPurchaseProcessId(null);
        order.setBillNo("BILL-1");
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);

        AppInstallmentJourneyVo result = journeyService.getJourney("MO1");

        assertEquals("STORE_ASSISTED", result.getSource());
        assertEquals("PURCHASE_FLOW", result.getCreditAvailability());
        assertEquals("COMPLETED", result.getCurrentStep());
        assertEquals("RESULT", result.getProgressStage());
        assertTrue(result.getAllowedActions().contains("VIEW_REPAYMENT"));
        assertFalse(result.getAllowedActions().contains("START_REPAYMENT"));
        verify(mallCreditService, never()).queryInstallmentJourney(any(), any());
    }

    @Test
    void storeAssistedPreRepaymentJourneyDoesNotFallBackToLegacyCredit() {
        MallOrder order = order(OrderStatusEnum.DISBURSING.getCode());
        order.setSource("STORE_ASSISTED");
        order.setPurchaseProcessId(null);
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);

        AppInstallmentJourneyVo result = journeyService.getJourney("MO1");

        assertEquals("STORE_ASSISTED", result.getSource());
        assertEquals("PURCHASE_FLOW", result.getCreditAvailability());
        assertEquals("UNKNOWN", result.getCurrentStep());
        assertEquals("DELIVERY", result.getProgressStage());
        assertTrue(result.getAllowedActions().isEmpty());
        verify(mallCreditService, never()).queryInstallmentJourney(any(), any());
    }

    @Test
    void purchaseJourneyProjectsVersionedCreditStepsToInstallmentStages() {
        MallOrder order = order(OrderStatusEnum.PENDING_CREDIT.getCode());
        order.setPurchaseProcessId(99L);
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        Map<String, String> expected = Map.ofEntries(
            Map.entry("FILL_DRAFT", "DRAFT"),
            Map.entry("SUBMIT", "DRAFT"),
            Map.entry("IDENTITY", "IDENTITY"),
            Map.entry("RISK", "RISK"),
            Map.entry("REJECTED", "RISK"),
            Map.entry("CONFIRM", "PLAN"),
            Map.entry("OFFER_UNAVAILABLE", "PLAN"),
            Map.entry("SIGN", "CONTRACT"),
            Map.entry("DOWNLOAD_CONTRACT", "CONTRACT"),
            Map.entry("DOWN_PAYMENT", "DOWN_PAYMENT"),
            Map.entry("DELIVERY", "DELIVERY"));

        expected.forEach((nextStep, progressStage) -> {
            RemoteCreditGrantStateVo state = new RemoteCreditGrantStateVo();
            state.setNextStep(nextStep);
            when(mallCreditService.getCreditGrantState("MO1", 7L)).thenReturn(state);

            AppInstallmentJourneyVo result = journeyService.getJourney("MO1");

            assertEquals("UNKNOWN", result.getCurrentStep());
            assertEquals(progressStage, result.getProgressStage());
        });
    }

    @Test
    void purchaseJourneyKeepsWaitingLoanAndLoanExceptionInDeliveryStage() {
        for (String status : List.of(OrderStatusEnum.DISBURSING.getCode(), OrderStatusEnum.LOAN_REJECTED.getCode())) {
            MallOrder order = order(status);
            order.setSource("STORE_ASSISTED");
            when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);

            AppInstallmentJourneyVo result = journeyService.getJourney("MO1");

            assertEquals("DELIVERY", result.getProgressStage());
            assertEquals("UNKNOWN", result.getCurrentStep());
        }
        verify(mallCreditService, never()).getCreditGrantState(anyString(), any());
    }

    @Test
    void purchaseJourneyDoesNotFabricateStageWhenVersionedCreditStateIsUnavailable() {
        MallOrder order = order(OrderStatusEnum.PENDING_CREDIT.getCode());
        order.setPurchaseProcessId(99L);
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        when(mallCreditService.getCreditGrantState("MO1", 7L)).thenThrow(new IllegalStateException("timeout"));

        AppInstallmentJourneyVo result = journeyService.getJourney("MO1");

        assertEquals("UNKNOWN", result.getCurrentStep());
        assertNull(result.getProgressStage());
    }

    @Test
    void purchaseFlowRepayingJourneyExposesRepaymentViewAndActions() {
        MallOrder order = order(OrderStatusEnum.REPAYING.getCode());
        order.setPurchaseProcessId(99L);
        order.setBillNo("BILL-1");
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        MallPurchaseProcess process = new MallPurchaseProcess();
        process.setProcessId(99L);
        process.setProcessNo("P1");
        when(processMapper.selectById(99L)).thenReturn(process);

        AppInstallmentJourneyVo result = journeyService.getJourney("MO1");

        assertEquals("P1", result.getProcessNo());
        assertEquals("PURCHASE_FLOW", result.getCreditAvailability());
        assertEquals("REPAYMENT", result.getCurrentStep());
        assertEquals("RESULT", result.getProgressStage());
        assertTrue(result.getAllowedActions().containsAll(List.of(
            "VIEW_REPAYMENT", "START_REPAYMENT", "QUERY_PAYMENT", "RECOVER_PAYMENT")));
        verify(orderService).reconcileSettlement(order);
        verify(mallCreditService, never()).queryInstallmentJourney(any(), any());
    }

    @Test
    void purchaseFlowRepayingJourneyWithoutBillDoesNotAllowRepaymentStart() {
        MallOrder order = order(OrderStatusEnum.REPAYING.getCode());
        order.setPurchaseProcessId(99L);
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        MallPurchaseProcess process = new MallPurchaseProcess();
        process.setProcessId(99L);
        process.setProcessNo("P1");
        when(processMapper.selectById(99L)).thenReturn(process);

        AppInstallmentJourneyVo result = journeyService.getJourney("MO1");

        assertEquals("REPAYMENT", result.getCurrentStep());
        assertTrue(result.getAllowedActions().contains("VIEW_REPAYMENT"));
        assertFalse(result.getAllowedActions().contains("START_REPAYMENT"));
    }

    @Test
    void purchaseFlowCompletedJourneyExposesRepaymentViewOnly() {
        MallOrder order = order(OrderStatusEnum.COMPLETED.getCode());
        order.setPurchaseProcessId(99L);
        order.setBillNo("BILL-1");
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        MallPurchaseProcess process = new MallPurchaseProcess();
        process.setProcessId(99L);
        process.setProcessNo("P1");
        when(processMapper.selectById(99L)).thenReturn(process);

        AppInstallmentJourneyVo result = journeyService.getJourney("MO1");

        assertEquals("COMPLETED", result.getCurrentStep());
        assertEquals("RESULT", result.getProgressStage());
        assertTrue(result.getAllowedActions().contains("VIEW_REPAYMENT"));
        assertFalse(result.getAllowedActions().contains("START_REPAYMENT"));
    }

    @Test
    void paymentListPropagatesManualReviewAlongsideOriginalPostingFailure() {
        MallOrder order = order(OrderStatusEnum.REPAYING.getCode());
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        RemoteInstallmentPaymentVo remote = new RemoteInstallmentPaymentVo();
        remote.setPaymentNo("PAY-MR1");
        remote.setPaymentType("REPAYMENT");
        remote.setStatus("SUCCESS");
        remote.setFinalFlag("Y");
        remote.setLocalPostingStatus("FAILED");
        remote.setPostingError("POSTING_FAILED: 待核销还款计划不足");
        remote.setManualReviewStatus("RESOLVED");
        remote.setManualReviewReason("已核对重复支付，等待退款处置");
        when(mallCreditService.listInstallmentPayments("MO1", 7L, "REPAYMENT")).thenReturn(List.of(remote));

        List<AppInstallmentPaymentVo> result = journeyService.listPayments("MO1", "repayment");

        assertEquals(1, result.size());
        AppInstallmentPaymentVo payment = result.getFirst();
        assertEquals("SUCCESS", payment.getStatus());
        assertEquals("Y", payment.getFinalFlag());
        assertEquals("FAILED", payment.getLocalPostingStatus());
        assertEquals("POSTING_FAILED: 待核销还款计划不足", payment.getPostingError());
        assertEquals("RESOLVED", payment.getManualReviewStatus());
        assertEquals("已核对重复支付，等待退款处置", payment.getManualReviewReason());
    }

    @Test
    void startRepaymentPassesEarlySettlementIntentToCredit() {
        MallOrder order = order(OrderStatusEnum.REPAYING.getCode());
        order.setBillNo("BILL-1");
        order.setCurrency("MXN");
        when(orderAccess.requireOwnedInstallment("MO1", 7L)).thenReturn(order);
        RemoteInstallmentPaymentVo remote = new RemoteInstallmentPaymentVo();
        remote.setPaymentNo("PAY-E1");
        remote.setPaymentType("REPAYMENT");
        remote.setStatus("WAIT_PAY");
        when(mallCreditService.startInstallmentPayment(any())).thenReturn(remote);
        AppInstallmentPaymentBo bo = new AppInstallmentPaymentBo();
        bo.setRequestId("repay-early-1");
        bo.setChannel("oxxo");
        bo.setAmount(new BigDecimal("150.00"));
        bo.setEarlySettlement(true);

        var result = journeyService.startRepayment("MO1", bo);

        assertEquals("PAY-E1", result.getPaymentNo());
        ArgumentCaptor<RemoteInstallmentPaymentBo> captor = ArgumentCaptor.forClass(RemoteInstallmentPaymentBo.class);
        verify(mallCreditService).startInstallmentPayment(captor.capture());
        assertEquals("REPAYMENT", captor.getValue().getPaymentType());
        assertEquals("BILL-1", captor.getValue().getBillNo());
        assertEquals("OXXO", captor.getValue().getChannel());
        assertEquals(0, new BigDecimal("150.00").compareTo(captor.getValue().getAmount()));
        assertEquals(Boolean.TRUE, captor.getValue().getEarlySettlement());
        assertNull(captor.getValue().getPeriodNo());
    }

    private MallOrder order(String status) {
        MallOrder order = new MallOrder();
        order.setOrderId(1L);
        order.setOrderNo("MO1");
        order.setUserId(7L);
        order.setCreditApplyNo("CA1");
        order.setPayType(PayTypeEnum.INSTALLMENT.getCode());
        order.setStatus(status);
        return order;
    }

    private MallInstallmentSubmission submission(String status) {
        MallInstallmentSubmission submission = new MallInstallmentSubmission();
        submission.setSubmissionId(10L);
        submission.setOrderId(1L);
        submission.setOrderNo("MO1");
        submission.setUserId(7L);
        submission.setRequestId("REQ1");
        submission.setCreditApplyNo("CA1");
        submission.setStatus(status);
        submission.setVersion(2);
        return submission;
    }

    private RemoteCreditJourneyVo credit(String step) {
        RemoteCreditJourneyVo credit = new RemoteCreditJourneyVo();
        credit.setMallOrderNo("MO1");
        credit.setCreditApplyNo("CA1");
        credit.setCustomerId(7L);
        credit.setCurrentStep(step);
        credit.setProcessStatus("PROCESSING");
        credit.setBizStatus("APPLYING");
        credit.setRiskStatus("PROCESSING");
        credit.setKycStatus("PENDING");
        credit.setAllowedActions(List.of("QUERY_RISK"));
        credit.setVersion(1);
        return credit;
    }

    private RemoteIdentityVerificationVo identity(String requestId, String orderNo, String applyNo) {
        RemoteIdentityVerificationVo result = new RemoteIdentityVerificationVo();
        result.setVerificationRequestId(requestId);
        result.setMallOrderNo(orderNo);
        result.setCreditApplyNo(applyNo);
        result.setCustomerId(7L);
        result.setVerificationType("OCR");
        result.setStatus("PROCESSING");
        return result;
    }

    private RemoteCreditActionVo revisionReceipt() {
        RemoteCreditActionVo action = action("REV1", "REVISION_PENDING", null);
        action.setContractId(99L);
        action.setPreviousContractVersion(3);
        action.setContractVersion(4);
        action.setContentResourceRef("oss://credit/contract/original");
        return action;
    }

    private AppInstallmentContractReviseBo revisionBo() {
        AppInstallmentContractReviseBo bo = new AppInstallmentContractReviseBo();
        bo.setRevisionRequestId("REV1");
        bo.setContractId(99L);
        bo.setContractVersion(3);
        bo.setReason("客户信息依法更正");
        bo.setEvidenceResourceRef("oss://credit/contract/revision-evidence");
        bo.setEvidenceSha256("e".repeat(64));
        return bo;
    }

    private AppInstallmentSupplementSubmitBo supplementBo() {
        AppInstallmentSupplementSubmitBo bo = new AppInstallmentSupplementSubmitBo();
        bo.setRequestId("SUP1");
        bo.setItemCode("INCOME");
        bo.setContent(Map.of("incomeNote", "actualizado"));
        AppSupplementEvidenceBo evidence = new AppSupplementEvidenceBo();
        evidence.setEvidenceResourceRef("oss://credit/supplement/7/MO1/income.enc");
        evidence.setEvidenceSha256("a".repeat(64));
        bo.setEvidenceRefs(List.of(evidence));
        return bo;
    }

    private RemoteInstallmentSupplementVo supplement(String itemCode, LocalDateTime dueTime, String status) {
        RemoteInstallmentSupplementVo supplement = new RemoteInstallmentSupplementVo();
        supplement.setItemCode(itemCode);
        supplement.setDueTime(dueTime);
        supplement.setStatus(status);
        return supplement;
    }

    private RemoteRepayScheduleVo schedule() {
        RemoteRepayScheduleVo schedule = new RemoteRepayScheduleVo();
        schedule.setPeriod(1);
        schedule.setPrincipal(new BigDecimal("666.67"));
        schedule.setInterest(new BigDecimal("160"));
        schedule.setRemainAmount(new BigDecimal("826.67"));
        schedule.setBizStatus("PENDING");
        return schedule;
    }

    private RemoteCreditActionVo action(String requestId, String status, String reason) {
        RemoteCreditActionVo action = new RemoteCreditActionVo();
        action.setActionRequestId(requestId);
        action.setStatus(status);
        action.setReason(reason);
        return action;
    }
}

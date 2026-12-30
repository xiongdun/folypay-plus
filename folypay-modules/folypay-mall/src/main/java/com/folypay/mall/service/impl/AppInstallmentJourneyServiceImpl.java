package com.folypay.mall.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.credit.api.domain.RemoteContractContentVo;
import com.folypay.credit.api.domain.RemoteCreditActionVo;
import com.folypay.credit.api.domain.RemoteCreditBehaviorReceiptVo;
import com.folypay.credit.api.domain.RemoteCreditBehaviorReportBo;
import com.folypay.credit.api.domain.RemoteCreditDeviceReportBo;
import com.folypay.credit.api.domain.RemoteCreditDeviceReportResult;
import com.folypay.credit.api.domain.RemoteCreditGrantStateVo;
import com.folypay.credit.api.domain.RemoteCreditJourneyVo;
import com.folypay.credit.api.domain.RemoteIdentityOcrFieldVo;
import com.folypay.credit.api.domain.RemoteIdentityVerificationBo;
import com.folypay.credit.api.domain.RemoteIdentityVerificationVo;
import com.folypay.credit.api.domain.RemoteInstallmentConsentRevokeBo;
import com.folypay.credit.api.domain.RemoteInstallmentContractRevisionBo;
import com.folypay.credit.api.domain.RemoteInstallmentContractSignBo;
import com.folypay.credit.api.domain.RemoteInstallmentPlanConfirmBo;
import com.folypay.credit.api.domain.RemoteInstallmentPaymentBo;
import com.folypay.credit.api.domain.RemoteInstallmentPaymentVo;
import com.folypay.credit.api.domain.RemoteInstallmentPlanVo;
import com.folypay.credit.api.domain.RemoteInstallmentSupplementSubmitBo;
import com.folypay.credit.api.domain.RemoteInstallmentSupplementVo;
import com.folypay.credit.api.domain.RemoteRepayPlanVo;
import com.folypay.credit.api.domain.RemoteSupplementEvidence;
import com.folypay.credit.api.domain.RemoteRepayScheduleVo;
import com.folypay.mall.api.domain.RemoteInstallmentLoanSettledBo;
import com.folypay.mall.config.properties.MallInstallmentProperties;
import com.folypay.mall.core.MallTime;
import com.folypay.mall.credit.MallCreditService;
import com.folypay.mall.domain.MallInstallmentDraft;
import com.folypay.mall.domain.MallInstallmentSubmission;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.bo.AppCreditBehaviorReportBo;
import com.folypay.mall.domain.bo.AppCreditDeviceReportBo;
import com.folypay.mall.domain.bo.AppIdentityVerificationStartBo;
import com.folypay.mall.domain.bo.AppInstallmentConsentRevokeBo;
import com.folypay.mall.domain.bo.AppInstallmentContractReviseBo;
import com.folypay.mall.domain.bo.AppInstallmentContractSignBo;
import com.folypay.mall.domain.bo.AppInstallmentPlanConfirmBo;
import com.folypay.mall.domain.bo.AppInstallmentPaymentBo;
import com.folypay.mall.domain.bo.AppInstallmentSupplementSubmitBo;
import com.folypay.mall.domain.bo.AppSupplementEvidenceBo;
import com.folypay.mall.domain.vo.AppContractContentVo;
import com.folypay.mall.domain.vo.AppIdentityOcrFieldVo;
import com.folypay.mall.domain.vo.AppIdentityVerificationVo;
import com.folypay.mall.domain.vo.AppInstallmentActionVo;
import com.folypay.mall.domain.vo.AppInstallmentJourneyVo;
import com.folypay.mall.domain.vo.AppInstallmentListItemVo;
import com.folypay.mall.domain.vo.AppInstallmentPaymentVo;
import com.folypay.mall.domain.vo.AppInstallmentPlanVo;
import com.folypay.mall.domain.vo.AppInstallmentSupplementVo;
import com.folypay.mall.domain.vo.AppRepayPlanVo;
import com.folypay.mall.domain.vo.AppRepayScheduleVo;
import com.folypay.mall.enums.InstallmentActionEnum;
import com.folypay.mall.enums.InstallmentJourneyStepEnum;
import com.folypay.mall.enums.InstallmentSubmissionStatusEnum;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.enums.PayTypeEnum;
import com.folypay.mall.mapper.MallInstallmentDraftMapper;
import com.folypay.mall.mapper.MallInstallmentSubmissionMapper;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.purchase.domain.MallPurchaseProcess;
import com.folypay.mall.purchase.mapper.MallPurchaseProcessMapper;
import com.folypay.mall.service.IAppInstallmentJourneyService;
import com.folypay.mall.service.IMallOrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 客户分期旅程编排实现,仅组合服务端订单与credit事实。
 *
 * @author xiongdun
 * @since 2026/12/19
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AppInstallmentJourneyServiceImpl implements IAppInstallmentJourneyService {

    private static final String AVAILABLE = "AVAILABLE";
    private static final String DEGRADED = "DEGRADED";
    private static final String PURCHASE_FLOW = "PURCHASE_FLOW";
    private static final String UNKNOWN = "UNKNOWN";
    private static final String PROGRESS_RESULT = "RESULT";

    private final AppInstallmentOrderAccess orderAccess;
    private final MallInstallmentSubmissionMapper submissionMapper;
    private final MallInstallmentDraftMapper draftMapper;
    private final MallOrderMapper orderMapper;
    private final MallPurchaseProcessMapper processMapper;
    private final MallCreditService mallCreditService;
    private final IMallOrderService orderService;
    private final MallInstallmentProperties installmentProperties;

    @Override
    public PageResult<AppInstallmentListItemVo> queryMyPage(PageQuery pageQuery) {
        Page<MallOrder> page = orderMapper.selectPage(pageQuery.build(), QueryBuilder.lambda(MallOrder.class)
            .eq(MallOrder::getUserId, currentUserId())
            .eq(MallOrder::getPayType, PayTypeEnum.INSTALLMENT.getCode())
            .orderByDesc(MallOrder::getOrderId)
            .build());
        Set<Long> processIds = page.getRecords().stream().map(MallOrder::getPurchaseProcessId)
            .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> processNos = processNos(processIds);
        List<AppInstallmentListItemVo> records = page.getRecords().stream().map(order -> {
            AppInstallmentListItemVo vo = new AppInstallmentListItemVo();
            vo.setMallOrderNo(order.getOrderNo());
            vo.setProcessNo(order.getPurchaseProcessId() == null ? null : processNos.get(order.getPurchaseProcessId()));
            vo.setSource(order.getSource());
            vo.setCreditApplyNo(order.getCreditApplyNo());
            vo.setLoanRequestId(order.getLoanRequestId());
            vo.setBillNo(order.getBillNo());
            vo.setOrderStatus(order.getStatus());
            vo.setDownPaymentStatus(order.getDownPaymentStatus());
            vo.setTotalAmount(order.getTotalAmount());
            vo.setDownPayment(order.getDownPayment());
            vo.setInstallmentAmount(order.getInstallmentAmount());
            vo.setInstallmentTerm(order.getInstallmentTerm());
            vo.setCurrency(order.getCurrency());
            vo.setCreateTime(order.getCreateTime());
            return vo;
        }).toList();
        return PageResult.build(records, page.getTotal());
    }

    @Override
    public AppInstallmentJourneyVo getJourney(String orderNo) {
        Long customerId = currentUserId();
        MallOrder order = orderAccess.requireOwnedInstallment(orderNo, customerId);
        if (OrderStatusEnum.REPAYING.getCode().equals(order.getStatus())
            && StringUtils.isNotBlank(order.getBillNo())) {
            orderService.reconcileSettlement(order);
        }
        MallInstallmentSubmission submission = latestSubmission(order);
        AppInstallmentJourneyVo vo = baseProjection(order, submission);
        if (order.getPurchaseProcessId() != null || isStoreAssisted(order)) {
            vo.setCreditAvailability(PURCHASE_FLOW);
            if (OrderStatusEnum.REPAYING.getCode().equals(order.getStatus())) {
                vo.setCurrentStep(InstallmentJourneyStepEnum.REPAYMENT.name());
                List<String> actions = new ArrayList<>();
                actions.add(InstallmentActionEnum.VIEW_REPAYMENT.name());
                if (StringUtils.isNotBlank(order.getBillNo())) {
                    actions.add(InstallmentActionEnum.START_REPAYMENT.name());
                }
                actions.add(InstallmentActionEnum.QUERY_PAYMENT.name());
                actions.add(InstallmentActionEnum.RECOVER_PAYMENT.name());
                vo.setAllowedActions(actions);
            } else if (OrderStatusEnum.COMPLETED.getCode().equals(order.getStatus())) {
                vo.setCurrentStep(InstallmentJourneyStepEnum.COMPLETED.name());
                vo.setAllowedActions(List.of(InstallmentActionEnum.VIEW_REPAYMENT.name(),
                    InstallmentActionEnum.QUERY_PAYMENT.name(), InstallmentActionEnum.RECOVER_PAYMENT.name()));
            } else {
                vo.setAllowedActions(List.of());
            }
            vo.setProgressStage(purchaseProgressStage(order));
            return vo;
        }
        RemoteCreditJourneyVo credit;
        try {
            credit = mallCreditService.queryInstallmentJourney(order, customerId);
            if (!validCreditOwnership(order, customerId, credit)) {
                throw new ServiceException("credit旅程归属或编号冲突");
            }
        } catch (RuntimeException exception) {
            log.warn("credit旅程暂不可用,orderNo={},reason={}", order.getOrderNo(),
                exception.getClass().getSimpleName());
            degrade(vo);
            return vo;
        }

        vo.setCreditAvailability(AVAILABLE);
        vo.setProcessStatus(StringUtils.blankToDefault(credit.getProcessStatus(), UNKNOWN));
        vo.setBizStatus(StringUtils.blankToDefault(credit.getBizStatus(), UNKNOWN));
        vo.setRiskStatus(StringUtils.blankToDefault(credit.getRiskStatus(), UNKNOWN));
        vo.setKycStatus(StringUtils.blankToDefault(credit.getKycStatus(), UNKNOWN));
        vo.setRequiredVerificationTypes(copy(credit.getRequiredVerificationTypes()));
        vo.setVerifications(copy(credit.getVerifications()).stream().map(this::toIdentityVo).toList());
        vo.setRequiredSupplements(copy(credit.getRequiredSupplements()).stream()
            .map(item -> toSupplementVo(item, vo.getQueriedAt())).toList());
        vo.setPlanId(credit.getPlanId());
        vo.setPlanVersion(credit.getPlanVersion());
        vo.setPlanStatus(credit.getPlanStatus());
        vo.setAvailablePlans(copy(credit.getAvailablePlans()).stream().map(this::toPlanVo).toList());
        vo.setContractId(credit.getContractId());
        vo.setContractVersion(credit.getContractVersion());
        vo.setContractStatus(credit.getContractStatus());
        vo.setContentResourceRef(credit.getContentResourceRef());
        vo.setEvidenceResourceRef(credit.getEvidenceResourceRef());
        vo.setEvidenceSha256(credit.getEvidenceSha256());
        vo.setSignedTime(credit.getSignedTime());
        vo.setVersion(Math.max(vo.getVersion(), credit.getVersion() != null ? credit.getVersion().longValue() : 0L));
        applyCurrentStep(vo, order, submission, credit);
        vo.setProgressStage(legacyProgressStage(vo.getCurrentStep()));
        return vo;
    }

    /** 购买流程的展示阶段只读取当前订单和版本化授信导航，不改变订单办理动作。 */
    private String purchaseProgressStage(MallOrder order) {
        String orderStatus = order.getStatus();
        if (OrderStatusEnum.DISBURSING.getCode().equals(orderStatus)
            || OrderStatusEnum.LOAN_REJECTED.getCode().equals(orderStatus)) {
            return InstallmentJourneyStepEnum.DELIVERY.name();
        }
        if (OrderStatusEnum.REPAYING.getCode().equals(orderStatus)
            || OrderStatusEnum.COMPLETED.getCode().equals(orderStatus)) {
            return PROGRESS_RESULT;
        }
        RemoteCreditGrantStateVo state;
        try {
            state = mallCreditService.getCreditGrantState(order.getOrderNo(), order.getUserId());
        } catch (RuntimeException exception) {
            log.warn("版本化授信状态暂不可用,orderNo={},reason={}", order.getOrderNo(),
                exception.getClass().getSimpleName());
            return null;
        }
        if (state == null) {
            return null;
        }
        return switch (StringUtils.blankToDefault(state.getNextStep(), UNKNOWN)) {
            case "FILL_DRAFT", "SUBMIT" -> InstallmentJourneyStepEnum.DRAFT.name();
            case "IDENTITY" -> InstallmentJourneyStepEnum.IDENTITY.name();
            case "RISK", "REJECTED" -> InstallmentJourneyStepEnum.RISK.name();
            case "CONFIRM", "OFFER_UNAVAILABLE" -> InstallmentJourneyStepEnum.PLAN.name();
            case "SIGN", "DOWNLOAD_CONTRACT" -> InstallmentJourneyStepEnum.CONTRACT.name();
            case "DOWN_PAYMENT" -> InstallmentJourneyStepEnum.DOWN_PAYMENT.name();
            case "DELIVERY" -> InstallmentJourneyStepEnum.DELIVERY.name();
            default -> null;
        };
    }

    /** 普通分期旅程按办理进度投影到主流程八阶段，放款与还款仍保留原办理步骤。 */
    private String legacyProgressStage(String currentStep) {
        if (currentStep == null) {
            return null;
        }
        return switch (currentStep) {
            case "DRAFT", "SUBMITTING" -> InstallmentJourneyStepEnum.DRAFT.name();
            case "IDENTITY" -> InstallmentJourneyStepEnum.IDENTITY.name();
            case "RISK", "SUPPLEMENT" -> InstallmentJourneyStepEnum.RISK.name();
            case "PLAN" -> InstallmentJourneyStepEnum.PLAN.name();
            case "CONTRACT" -> InstallmentJourneyStepEnum.CONTRACT.name();
            case "DOWN_PAYMENT" -> InstallmentJourneyStepEnum.DOWN_PAYMENT.name();
            case "DELIVERY", "DISBURSEMENT" -> InstallmentJourneyStepEnum.DELIVERY.name();
            case "REPAYMENT", "COMPLETED" -> PROGRESS_RESULT;
            default -> null;
        };
    }

    @Override
    public AppIdentityVerificationVo startIdentity(String orderNo, AppIdentityVerificationStartBo bo) {
        Long customerId = currentUserId();
        MallOrder order = orderAccess.requireOwnedInstallment(orderNo, customerId);
        validateEvidence(bo);
        RemoteIdentityVerificationBo request = new RemoteIdentityVerificationBo();
        request.setVerificationRequestId(bo.getVerificationRequestId());
        request.setMallOrderNo(order.getOrderNo());
        request.setCreditApplyNo(requireCreditApplyNo(order));
        Long creditCustomerId = creditCustomerId(order, customerId);
        request.setCustomerId(creditCustomerId);
        request.setVerificationType(bo.getVerificationType());
        request.setEvidenceResourceRef(bo.getEvidenceResourceRef());
        request.setEvidenceSha256(bo.getEvidenceSha256());
        request.setDocumentHash(bo.getDocumentHash());
        RemoteIdentityVerificationVo result = mallCreditService.startIdentityVerification(request);
        return verifiedIdentityResult(order, creditCustomerId, result);
    }

    @Override
    public AppIdentityVerificationVo getIdentity(String orderNo, String verificationRequestId) {
        Long customerId = currentUserId();
        MallOrder order = orderAccess.requireOwnedInstallment(orderNo, customerId);
        Long creditCustomerId = creditCustomerId(order, customerId);
        RemoteIdentityVerificationVo result = mallCreditService.getIdentityVerification(
            order.getOrderNo(), requireCreditApplyNo(order), creditCustomerId, verificationRequestId);
        return verifiedIdentityResult(order, creditCustomerId, result);
    }

    @Override
    public AppIdentityVerificationVo recoverIdentity(String orderNo, String verificationRequestId) {
        Long customerId = currentUserId();
        MallOrder order = orderAccess.requireOwnedInstallment(orderNo, customerId);
        Long creditCustomerId = creditCustomerId(order, customerId);
        RemoteIdentityVerificationVo result = mallCreditService.recoverIdentityVerification(
            order.getOrderNo(), requireCreditApplyNo(order), creditCustomerId, verificationRequestId);
        return verifiedIdentityResult(order, creditCustomerId, result);
    }

    /** 版本化申请（含门店代客订单）的身份接口使用 credit 内部客户ID；旧旅程继续使用原商城客户ID。 */
    private Long creditCustomerId(MallOrder order, Long customerId) {
        if (order.getPurchaseProcessId() == null && StringUtils.isBlank(order.getCreditApplyNo())) {
            return customerId;
        }
        com.folypay.credit.api.domain.RemoteCreditGrantStateVo state =
            mallCreditService.getCreditGrantState(order.getOrderNo(), customerId);
        if (state != null) {
            if (state.getCreditCustomerId() == null || !customerId.equals(state.getCustomerUserId())
                || !order.getOrderNo().equals(state.getMallOrderNo())) {
                throw new ServiceException("授信申请客户归属不匹配");
            }
            return state.getCreditCustomerId();
        }
        if (order.getPurchaseProcessId() != null) {
            throw new ServiceException("版本化授信申请尚未就绪");
        }
        return customerId;
    }

    @Override
    public AppInstallmentActionVo submitSupplement(String orderNo, AppInstallmentSupplementSubmitBo bo) {
        Long customerId = currentUserId();
        MallOrder order = orderAccess.requireOwnedInstallment(orderNo, customerId);
        boolean hasContent = bo.getContent() != null && !bo.getContent().isEmpty();
        boolean hasEvidence = bo.getEvidenceRefs() != null && !bo.getEvidenceRefs().isEmpty();
        if (!hasContent && !hasEvidence) {
            throw new ServiceException("content/evidenceRefs: 补充字段和材料引用不能同时为空");
        }
        RemoteInstallmentSupplementSubmitBo request = new RemoteInstallmentSupplementSubmitBo();
        request.setRequestId(bo.getRequestId());
        request.setMallOrderNo(order.getOrderNo());
        request.setCreditApplyNo(requireCreditApplyNo(order));
        request.setCustomerId(customerId);
        request.setItemCode(bo.getItemCode());
        request.setContent(bo.getContent());
        request.setEvidenceRefs(copy(bo.getEvidenceRefs()).stream().map(this::toSupplementEvidence).toList());
        return actionResult(bo.getRequestId(), mallCreditService.submitInstallmentSupplement(request));
    }

    @Override
    public AppInstallmentActionVo getSupplement(String orderNo, String requestId) {
        Long customerId = currentUserId();
        MallOrder order = orderAccess.requireOwnedInstallment(orderNo, customerId);
        return actionResult(requestId, mallCreditService.getInstallmentSupplement(
            order.getOrderNo(), requireCreditApplyNo(order), customerId, requestId));
    }

    private RemoteSupplementEvidence toSupplementEvidence(AppSupplementEvidenceBo source) {
        RemoteSupplementEvidence target = new RemoteSupplementEvidence();
        target.setEvidenceResourceRef(source.getEvidenceResourceRef());
        target.setEvidenceSha256(source.getEvidenceSha256());
        return target;
    }

    @Override
    public AppInstallmentActionVo confirmPlan(String orderNo, AppInstallmentPlanConfirmBo bo) {
        Long customerId = currentUserId();
        MallOrder order = orderAccess.requireOwnedInstallment(orderNo, customerId);
        RemoteInstallmentPlanConfirmBo request = new RemoteInstallmentPlanConfirmBo();
        request.setConfirmationRequestId(bo.getConfirmationRequestId());
        request.setMallOrderNo(order.getOrderNo());
        request.setCreditApplyNo(requireCreditApplyNo(order));
        request.setCustomerId(customerId);
        request.setPlanId(bo.getPlanId());
        request.setPlanVersion(bo.getPlanVersion());
        RemoteCreditActionVo result = mallCreditService.confirmInstallmentPlan(request);
        return actionResult(bo.getConfirmationRequestId(), result);
    }

    @Override
    public AppInstallmentActionVo signContract(String orderNo, AppInstallmentContractSignBo bo) {
        Long customerId = currentUserId();
        MallOrder order = orderAccess.requireOwnedInstallment(orderNo, customerId);
        RemoteInstallmentContractSignBo request = new RemoteInstallmentContractSignBo();
        request.setSignRequestId(bo.getSignRequestId());
        request.setMallOrderNo(order.getOrderNo());
        request.setCreditApplyNo(requireCreditApplyNo(order));
        request.setCustomerId(customerId);
        request.setContractId(bo.getContractId());
        request.setContractVersion(bo.getContractVersion());
        request.setEvidenceResourceRef(bo.getEvidenceResourceRef());
        request.setEvidenceSha256(bo.getEvidenceSha256());
        RemoteCreditActionVo result = mallCreditService.signInstallmentContract(request);
        return actionResult(bo.getSignRequestId(), result);
    }

    @Override
    public AppInstallmentActionVo reviseContract(String orderNo, AppInstallmentContractReviseBo bo) {
        Long customerId = currentUserId();
        MallOrder order = orderAccess.requireOwnedInstallment(orderNo, customerId);
        if (StringUtils.isBlank(bo.getEvidenceResourceRef()) != StringUtils.isBlank(bo.getEvidenceSha256())) {
            throw new ServiceException("evidence: 修订证据引用与SHA-256必须成对提供");
        }
        RemoteInstallmentContractRevisionBo request = new RemoteInstallmentContractRevisionBo();
        request.setRevisionRequestId(bo.getRevisionRequestId());
        request.setMallOrderNo(order.getOrderNo());
        request.setCreditApplyNo(requireCreditApplyNo(order));
        request.setCustomerId(customerId);
        request.setContractId(bo.getContractId());
        request.setContractVersion(bo.getContractVersion());
        request.setReason(bo.getReason());
        request.setEvidenceResourceRef(bo.getEvidenceResourceRef());
        request.setEvidenceSha256(bo.getEvidenceSha256());
        return actionResult(bo.getRevisionRequestId(),
            mallCreditService.requestInstallmentContractRevision(request));
    }

    @Override
    public AppInstallmentActionVo revokeConsent(String orderNo, AppInstallmentConsentRevokeBo bo) {
        Long customerId = currentUserId();
        MallOrder order = orderAccess.requireOwnedInstallment(orderNo, customerId);
        RemoteInstallmentConsentRevokeBo request = new RemoteInstallmentConsentRevokeBo();
        request.setRequestId(bo.getRequestId());
        request.setMallOrderNo(order.getOrderNo());
        request.setCreditApplyNo(requireCreditApplyNo(order));
        request.setCustomerId(customerId);
        request.setConsentType(bo.getConsentType());
        return actionResult(bo.getRequestId(), mallCreditService.revokeInstallmentConsent(request));
    }

    @Override
    public AppRepayPlanVo getRepaymentPlan(String orderNo) {
        Long customerId = currentUserId();
        MallOrder order = orderAccess.requireOwnedInstallment(orderNo, customerId);
        RemoteRepayPlanVo remote = mallCreditService.getInstallmentRepaymentPlan(orderNo, customerId);
        if (remote == null || StringUtils.isNotBlank(order.getBillNo())
            && StringUtils.isNotBlank(remote.getBillNo()) && !order.getBillNo().equals(remote.getBillNo())) {
            throw new ServiceException("还款计划不存在或借据归属冲突");
        }
        if (OrderStatusEnum.REPAYING.getCode().equals(order.getStatus())
            && ("SETTLED".equals(remote.getLoanStatus()) || "EARLY_SETTLED".equals(remote.getLoanStatus()))) {
            RemoteInstallmentLoanSettledBo settled = new RemoteInstallmentLoanSettledBo();
            settled.setOrderNo(order.getOrderNo());
            settled.setBillNo(StringUtils.blankToDefault(remote.getBillNo(), order.getBillNo()));
            settled.setMessage("借据已结清");
            orderService.applyLoanSettled(settled);
        }
        AppRepayPlanVo vo = new AppRepayPlanVo();
        vo.setMallOrderNo(order.getOrderNo());
        vo.setBillNo(remote.getBillNo());
        vo.setCurrency(remote.getCurrency());
        vo.setQueriedAt(MallTime.now());
        if (OrderStatusEnum.REPAYING.getCode().equals(order.getStatus())
            && "NOT_DISBURSED".equals(remote.getLoanStatus())) {
            throw new ServiceException("订单与借据状态冲突");
        }
        boolean notDisbursed = OrderStatusEnum.DISBURSING.getCode().equals(order.getStatus())
            || "NOT_DISBURSED".equals(remote.getLoanStatus()) || "DISBURSING".equals(remote.getLoanStatus());
        if (notDisbursed) {
            vo.setLoanStatus("NOT_DISBURSED");
            vo.setSchedules(List.of());
            return vo;
        }
        if (StringUtils.isNotBlank(remote.getBillNo()) || !copy(remote.getSchedules()).isEmpty()) {
            vo.setBillNo(remote.getBillNo());
        }
        vo.setLoanStatus(StringUtils.blankToDefault(remote.getLoanStatus(), UNKNOWN));
        vo.setPrincipal(remote.getPrincipal());
        vo.setLoanTerm(remote.getLoanTerm());
        vo.setInterestRate(remote.getInterestRate());
        vo.setCatRate(remote.getCatRate());
        vo.setRepayMethod(remote.getRepayMethod());
        vo.setDisburseTime(remote.getDisburseTime());
        vo.setTotalInterest(remote.getTotalInterest());
        vo.setTotalTax(remote.getTotalTax());
        vo.setTotalAmount(remote.getTotalAmount());
        vo.setSchedules(copy(remote.getSchedules()).stream().map(this::toScheduleVo).toList());
        return vo;
    }

    @Override
    public AppContractContentVo getContractContent(String orderNo, Long contractId, Integer contractVersion,
                                                    boolean temporaryUrlRequired) {
        Long customerId = currentUserId();
        MallOrder order = orderAccess.requireOwnedInstallment(orderNo, customerId);
        RemoteContractContentVo remote = mallCreditService.getInstallmentContractContent(
            order.getOrderNo(), customerId, contractId, contractVersion, temporaryUrlRequired);
        if (remote == null || !contractId.equals(remote.getContractId())
            || !contractVersion.equals(remote.getContractVersion())) {
            throw new ServiceException("合同不存在或版本不匹配");
        }
        if (StringUtils.isNotBlank(remote.getContentResourceRef())
            && !remote.getContentResourceRef().matches("^oss://[^\\s]+$")) {
            throw new ServiceException("合同资源引用不是受控oss://对象键");
        }
        if (StringUtils.isNotBlank(remote.getDownloadUrl())) {
            validateTemporaryUrl(remote.getDownloadUrl(), remote.getExpireTime());
        }
        if (StringUtils.isNotBlank(remote.getContentSha256())
            && !remote.getContentSha256().matches("[a-fA-F0-9]{64}")) {
            throw new ServiceException("合同正文摘要格式无效");
        }
        if (StringUtils.isBlank(remote.getContentResourceRef()) && StringUtils.isBlank(remote.getDownloadUrl())
            && StringUtils.isBlank(remote.getHtmlContent())) {
            throw new ServiceException("合同内容不存在");
        }
        AppContractContentVo vo = new AppContractContentVo();
        vo.setContractId(remote.getContractId());
        vo.setContractVersion(remote.getContractVersion());
        vo.setContentResourceRef(remote.getContentResourceRef());
        vo.setDownloadUrl(remote.getDownloadUrl());
        vo.setExpireTime(remote.getExpireTime());
        vo.setHtmlContent(remote.getHtmlContent());
        vo.setContentSha256(remote.getContentSha256());
        return vo;
    }

    @Override
    public RemoteCreditDeviceReportResult reportDevice(String orderNo, AppCreditDeviceReportBo bo) {
        if (bo == null || bo.getDevice() == null) {
            throw new ServiceException("设备信号不能为空");
        }
        Long customerId = currentUserId();
        MallOrder order = orderAccess.requireOwnedInstallment(orderNo, customerId);
        RemoteCreditDeviceReportBo request = new RemoteCreditDeviceReportBo();
        request.setMallOrderNo(order.getOrderNo());
        request.setCreditApplyNo(requireCreditApplyNo(order));
        request.setCustomerUserId(customerId);
        request.setDevice(bo.getDevice());
        return mallCreditService.reportCreditDevice(request);
    }

    @Override
    public RemoteCreditBehaviorReceiptVo reportBehaviorEvents(String orderNo, AppCreditBehaviorReportBo bo) {
        if (bo == null || bo.getEvents() == null || bo.getEvents().isEmpty()) {
            throw new ServiceException("行为事件批次不能为空");
        }
        Long customerId = currentUserId();
        MallOrder order = orderAccess.requireOwnedInstallment(orderNo, customerId);
        RemoteCreditBehaviorReportBo request = new RemoteCreditBehaviorReportBo();
        request.setMallOrderNo(order.getOrderNo());
        request.setCreditApplyNo(requireCreditApplyNo(order));
        request.setCustomerUserId(customerId);
        request.setBatchNo(bo.getBatchNo());
        request.setSessionId(bo.getSessionId());
        request.setSourcePlatform(bo.getSourcePlatform());
        request.setSdkVersion(bo.getSdkVersion());
        request.setDeviceId(bo.getDeviceId());
        request.setIp(bo.getIp());
        request.setEvents(bo.getEvents());
        return mallCreditService.reportCreditBehaviorEvents(request);
    }

    @Override
    public AppInstallmentPaymentVo startDownPayment(String orderNo, AppInstallmentPaymentBo bo) {
        Long customerId = currentUserId();
        MallOrder order = orderAccess.requireOwnedInstallment(orderNo, customerId);
        if (OrderStatusEnum.CANCELLED.getCode().equals(order.getStatus())) {
            throw new ServiceException("已取消订单不能发起首付");
        }
        if (order.getDownPayment() == null || order.getDownPayment().signum() <= 0) {
            throw new ServiceException("订单无首付金额");
        }
        if ("SUCCESS".equals(order.getDownPaymentStatus())) {
            return latestOrOwned(orderNo, customerId, order.getDownPaymentPaymentNo());
        }
        requirePaymentChannel(bo);
        RemoteInstallmentPaymentBo request = new RemoteInstallmentPaymentBo();
        request.setPaymentType("DOWN_PAYMENT");
        request.setRequestId(bo.getRequestId());
        request.setCustomerId(customerId);
        request.setMallOrderNo(order.getOrderNo());
        request.setAmount(order.getDownPayment());
        request.setCurrency(order.getCurrency());
        request.setChannel(upper(bo.getChannel()));
        return toPaymentVo(mallCreditService.startInstallmentPayment(request));
    }

    @Override
    public AppInstallmentPaymentVo startRepayment(String orderNo, AppInstallmentPaymentBo bo) {
        Long customerId = currentUserId();
        MallOrder order = orderAccess.requireOwnedInstallment(orderNo, customerId);
        if (!OrderStatusEnum.REPAYING.getCode().equals(order.getStatus()) || StringUtils.isBlank(order.getBillNo())) {
            throw new ServiceException("订单尚未放款或借据未生成,不能发起还款");
        }
        requirePaymentChannel(bo);
        RemoteInstallmentPaymentBo request = new RemoteInstallmentPaymentBo();
        request.setPaymentType("REPAYMENT");
        request.setRequestId(bo.getRequestId());
        request.setCustomerId(customerId);
        request.setMallOrderNo(order.getOrderNo());
        request.setBillNo(order.getBillNo());
        request.setRepayApplyId(bo.getRepayApplyId());
        request.setAmount(bo.getAmount());
        request.setCurrency(order.getCurrency());
        request.setChannel(upper(bo.getChannel()));
        request.setPeriodNo(bo.getPeriodNo());
        request.setEarlySettlement(bo.getEarlySettlement());
        return toPaymentVo(mallCreditService.startInstallmentPayment(request));
    }

    @Override
    public AppInstallmentPaymentVo getPayment(String orderNo, String paymentNo) {
        Long customerId = currentUserId();
        orderAccess.requireOwnedInstallment(orderNo, customerId);
        return toPaymentVo(mallCreditService.getInstallmentPayment(orderNo, customerId, paymentNo));
    }

    @Override
    public AppInstallmentPaymentVo recoverPayment(String orderNo, String paymentNo) {
        Long customerId = currentUserId();
        orderAccess.requireOwnedInstallment(orderNo, customerId);
        return toPaymentVo(mallCreditService.recoverInstallmentPayment(orderNo, customerId, paymentNo));
    }

    @Override
    public List<AppInstallmentPaymentVo> listPayments(String orderNo, String paymentType) {
        Long customerId = currentUserId();
        orderAccess.requireOwnedInstallment(orderNo, customerId);
        return mallCreditService.listInstallmentPayments(orderNo, customerId, upper(paymentType))
            .stream().map(this::toPaymentVo).toList();
    }

    private void validateTemporaryUrl(String url, java.time.LocalDateTime expireTime) {
        try {
            URI uri = URI.create(url);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || StringUtils.isBlank(uri.getHost())
                || expireTime == null || !expireTime.isAfter(MallTime.now())) {
                throw new ServiceException("合同下载地址必须为未过期的短期HTTPS地址");
            }
        } catch (IllegalArgumentException exception) {
            throw new ServiceException("合同下载地址不合法");
        }
    }

    private void requirePaymentChannel(AppInstallmentPaymentBo bo) {
        if (bo == null || StringUtils.isBlank(bo.getRequestId())
            || !bo.getRequestId().matches("[A-Za-z0-9_.:\\-]{1,128}")
            || StringUtils.isBlank(bo.getChannel())
            || !List.of("SPEI", "OXXO", "CARD", "PAY_PAGE").contains(upper(bo.getChannel()))) {
            throw new ServiceException("支付请求号或渠道不合法");
        }
    }

    private AppInstallmentPaymentVo latestOrOwned(String orderNo, Long customerId, String paymentNo) {
        if (StringUtils.isNotBlank(paymentNo)) {
            return toPaymentVo(mallCreditService.getInstallmentPayment(orderNo, customerId, paymentNo));
        }
        List<RemoteInstallmentPaymentVo> payments = mallCreditService.listInstallmentPayments(orderNo, customerId,
            "DOWN_PAYMENT");
        if (payments == null || payments.isEmpty()) {
            throw new ServiceException("首付已确认但支付交易不存在");
        }
        return toPaymentVo(payments.getFirst());
    }

    private AppInstallmentPaymentVo toPaymentVo(RemoteInstallmentPaymentVo source) {
        if (source == null) {
            throw new ServiceException("支付状态暂不可用");
        }
        AppInstallmentPaymentVo target = new AppInstallmentPaymentVo();
        target.setPaymentNo(source.getPaymentNo());
        target.setPaymentType(source.getPaymentType());
        target.setBusinessRequestNo(source.getBusinessRequestNo());
        target.setBusinessNo(source.getBusinessNo());
        target.setMallOrderNo(source.getMallOrderNo());
        target.setRepayApplyId(source.getRepayApplyId());
        target.setPeriodNo(source.getPeriodNo());
        target.setAmount(source.getAmount());
        target.setCurrency(source.getCurrency());
        target.setReceivedAmount(source.getReceivedAmount());
        target.setFeeAmount(source.getFeeAmount());
        target.setTaxAmount(source.getTaxAmount());
        target.setChannel(source.getChannel());
        target.setPayUrl(source.getPayUrl());
        target.setPaymentInstruction(source.getPaymentInstruction());
        target.setReferenceNo(source.getReferenceNo());
        target.setValidUntil(source.getValidUntil());
        target.setStatus(source.getStatus());
        target.setChannelResult(source.getChannelResult());
        target.setFinalFlag(source.getFinalFlag());
        target.setChannelTradeNo(source.getChannelTradeNo());
        target.setFailureCode(source.getFailureCode());
        target.setFailureMessage(source.getFailureMessage());
        target.setLocalPostingStatus(source.getLocalPostingStatus());
        target.setPostingError(source.getPostingError());
        target.setManualReviewStatus(source.getManualReviewStatus());
        target.setManualReviewReason(source.getManualReviewReason());
        target.setAcceptedTime(source.getAcceptedTime());
        target.setFinalTime(source.getFinalTime());
        target.setPostedTime(source.getPostedTime());
        target.setQueriedAt(source.getQueriedAt());
        return target;
    }

    private String upper(String value) {
        return value == null ? null : value.trim().toUpperCase(Locale.ROOT);
    }

    private boolean isStoreAssisted(MallOrder order) {
        return order != null && "STORE_ASSISTED".equals(order.getSource());
    }

    private AppInstallmentJourneyVo baseProjection(MallOrder order, MallInstallmentSubmission submission) {
        AppInstallmentJourneyVo vo = new AppInstallmentJourneyVo();
        vo.setMallOrderNo(order.getOrderNo());
        vo.setSource(order.getSource());
        if (order.getPurchaseProcessId() != null) {
            MallPurchaseProcess process = processMapper.selectById(order.getPurchaseProcessId());
            if (process != null) {
                vo.setProcessNo(process.getProcessNo());
            }
        }
        vo.setCreditApplyNo(order.getCreditApplyNo());
        vo.setLoanRequestId(order.getLoanRequestId());
        vo.setBillNo(order.getBillNo());
        vo.setDownPaymentStatus(StringUtils.blankToDefault(order.getDownPaymentStatus(), "NOT_STARTED"));
        vo.setDownPaymentAmount(order.getDownPayment());
        vo.setDownPaymentPaymentNo(order.getDownPaymentPaymentNo());
        vo.setDownPaymentChannel(order.getDownPaymentChannel());
        vo.setDownPaymentPaidTime(order.getDownPaymentPaidTime());
        vo.setDownPaymentReceiptAmount(order.getDownPaymentReceiptAmount());
        vo.setOrderStatus(order.getStatus());
        vo.setProcessStatus(UNKNOWN);
        vo.setBizStatus(UNKNOWN);
        vo.setRiskStatus(UNKNOWN);
        vo.setKycStatus(UNKNOWN);
        vo.setCurrentStep(InstallmentJourneyStepEnum.UNKNOWN.name());
        vo.setCreditAvailability(DEGRADED);
        vo.setQueriedAt(MallTime.now());
        vo.setVersion(submission != null && submission.getVersion() != null ? submission.getVersion().longValue() : 0L);
        if (submission != null) {
            vo.setSubmissionRequestId(submission.getRequestId());
            vo.setSubmissionStatus(submission.getStatus());
        }
        return vo;
    }

    private void applyCurrentStep(AppInstallmentJourneyVo vo, MallOrder order,
                                  MallInstallmentSubmission submission, RemoteCreditJourneyVo credit) {
        String localStep = localTerminalStep(order.getStatus());
        if (localStep != null) {
            vo.setCurrentStep(localStep);
            vo.setAllowedActions(localActions(localStep));
            return;
        }
        if (submission == null || InstallmentSubmissionStatusEnum.REJECTED.name().equals(submission.getStatus())) {
            vo.setCurrentStep(InstallmentJourneyStepEnum.DRAFT.name());
            if (installmentProperties.getJourney().isEnabled()) {
                vo.setAllowedActions(List.of(InstallmentActionEnum.SAVE_DRAFT.name(),
                    InstallmentActionEnum.SUBMIT_PROFILE.name()));
            } else if (submission != null || hasDraftHistory(order)) {
                vo.setAllowedActions(List.of(InstallmentActionEnum.SAVE_DRAFT.name()));
            } else {
                vo.setAllowedActions(List.of());
            }
            return;
        }
        if (InstallmentSubmissionStatusEnum.PENDING.name().equals(submission.getStatus())
            || InstallmentSubmissionStatusEnum.UNKNOWN.name().equals(submission.getStatus())) {
            vo.setCurrentStep(InstallmentJourneyStepEnum.SUBMITTING.name());
            vo.setAllowedActions(List.of(InstallmentActionEnum.SUBMIT_PROFILE.name(),
                InstallmentActionEnum.RETRY_QUERY.name()));
            return;
        }

        String remoteStep = StringUtils.blankToDefault(credit.getCurrentStep(), UNKNOWN);
        if ("COMPLETED".equals(remoteStep)) {
            if (order.getDownPayment() != null && order.getDownPayment().signum() > 0
                && !"SUCCESS".equals(order.getDownPaymentStatus())) {
                vo.setCurrentStep(InstallmentJourneyStepEnum.DOWN_PAYMENT.name());
                vo.setAllowedActions(List.of(InstallmentActionEnum.PAY_DOWN_PAYMENT.name(),
                    InstallmentActionEnum.QUERY_PAYMENT.name()));
                return;
            }
            remoteStep = InstallmentJourneyStepEnum.DELIVERY.name();
            List<String> actions = new ArrayList<>();
            actions.add(InstallmentActionEnum.VIEW_ORDER.name());
            if (credit.getContractId() != null && credit.getContractVersion() != null
                && (credit.getSignedTime() != null || StringUtils.isNotBlank(credit.getEvidenceResourceRef())
                    || "SIGNED".equals(credit.getContractStatus())
                    || "COMPLETED".equals(credit.getContractStatus()))) {
                actions.add(InstallmentActionEnum.REVISE_CONTRACT.name());
            }
            vo.setAllowedActions(actions);
        } else {
            vo.setAllowedActions(copy(credit.getAllowedActions()));
        }
        vo.setCurrentStep(remoteStep);
    }

    private String localTerminalStep(String orderStatus) {
        if (OrderStatusEnum.CANCELLED.getCode().equals(orderStatus)) {
            return InstallmentJourneyStepEnum.CANCELLED.name();
        }
        if (OrderStatusEnum.COMPLETED.getCode().equals(orderStatus)) {
            return InstallmentJourneyStepEnum.COMPLETED.name();
        }
        if (OrderStatusEnum.REPAYING.getCode().equals(orderStatus)) {
            return InstallmentJourneyStepEnum.REPAYMENT.name();
        }
        if (OrderStatusEnum.DISBURSING.getCode().equals(orderStatus)) {
            return InstallmentJourneyStepEnum.DISBURSEMENT.name();
        }
        if (OrderStatusEnum.CREDIT_REJECTED.getCode().equals(orderStatus)
            || OrderStatusEnum.LOAN_REJECTED.getCode().equals(orderStatus)) {
            return InstallmentJourneyStepEnum.REJECTED.name();
        }
        return null;
    }

    private List<String> localActions(String step) {
        if (InstallmentJourneyStepEnum.DISBURSEMENT.name().equals(step)) {
            return List.of(InstallmentActionEnum.QUERY_LOAN.name());
        }
        if (InstallmentJourneyStepEnum.REPAYMENT.name().equals(step)) {
            return List.of(InstallmentActionEnum.VIEW_REPAYMENT.name(),
                InstallmentActionEnum.START_REPAYMENT.name(),
                InstallmentActionEnum.QUERY_PAYMENT.name(),
                InstallmentActionEnum.RECOVER_PAYMENT.name());
        }
        if (InstallmentJourneyStepEnum.COMPLETED.name().equals(step)) {
            return List.of(InstallmentActionEnum.VIEW_REPAYMENT.name(),
                InstallmentActionEnum.QUERY_PAYMENT.name(),
                InstallmentActionEnum.RECOVER_PAYMENT.name());
        }
        if (InstallmentJourneyStepEnum.DELIVERY.name().equals(step)) {
            return List.of(InstallmentActionEnum.VIEW_ORDER.name());
        }
        return List.of();
    }

    private void degrade(AppInstallmentJourneyVo vo) {
        vo.setCreditAvailability(DEGRADED);
        vo.setCurrentStep(InstallmentJourneyStepEnum.UNKNOWN.name());
        vo.setAllowedActions(List.of(InstallmentActionEnum.RETRY_QUERY.name()));
        vo.setRequiredSupplements(List.of());
    }

    private boolean validCreditOwnership(MallOrder order, Long customerId, RemoteCreditJourneyVo credit) {
        return credit != null && order.getOrderNo().equals(credit.getMallOrderNo())
            && StringUtils.equals(order.getCreditApplyNo(), credit.getCreditApplyNo())
            && (credit.getCustomerId() == null || customerId.equals(credit.getCustomerId()));
    }

    private Map<Long, String> processNos(Set<Long> processIds) {
        if (processIds.isEmpty()) {
            return Map.of();
        }
        List<MallPurchaseProcess> processes = processMapper.selectByIds(processIds);
        if (processes == null) {
            return Map.of();
        }
        return processes.stream().collect(Collectors.toMap(MallPurchaseProcess::getProcessId, MallPurchaseProcess::getProcessNo));
    }

    private boolean hasDraftHistory(MallOrder order) {
        return draftMapper.exists(QueryBuilder.lambda(MallInstallmentDraft.class)
            .eq(MallInstallmentDraft::getOrderId, order.getOrderId())
            .eq(MallInstallmentDraft::getUserId, order.getUserId())
            .build());
    }

    private MallInstallmentSubmission latestSubmission(MallOrder order) {
        List<MallInstallmentSubmission> submissions = submissionMapper.selectList(
            QueryBuilder.lambda(MallInstallmentSubmission.class)
                .eq(MallInstallmentSubmission::getOrderId, order.getOrderId())
                .eq(MallInstallmentSubmission::getUserId, order.getUserId())
                .orderByDesc(MallInstallmentSubmission::getSubmissionId)
                .build());
        return submissions.isEmpty() ? null : submissions.getFirst();
    }

    private AppIdentityVerificationVo verifiedIdentityResult(MallOrder order, Long customerId,
                                                              RemoteIdentityVerificationVo result) {
        if (result == null || !order.getOrderNo().equals(result.getMallOrderNo())
            || !StringUtils.equals(order.getCreditApplyNo(), result.getCreditApplyNo())
            || (result.getCustomerId() != null && !customerId.equals(result.getCustomerId()))) {
            throw new ServiceException("身份验证结果不存在或归属冲突");
        }
        return toIdentityVo(result);
    }

    private AppInstallmentSupplementVo toSupplementVo(RemoteInstallmentSupplementVo source,
                                                       java.time.LocalDateTime queriedAt) {
        AppInstallmentSupplementVo target = new AppInstallmentSupplementVo();
        target.setItemCode(source.getItemCode());
        target.setDueTime(source.getDueTime());
        target.setStatus(source.getStatus());
        target.setExpired(source.getDueTime() != null && !source.getDueTime().isAfter(queriedAt));
        return target;
    }

    private AppInstallmentPlanVo toPlanVo(RemoteInstallmentPlanVo source) {
        AppInstallmentPlanVo target = new AppInstallmentPlanVo();
        target.setPlanId(source.getPlanId());
        target.setPlanVersion(source.getPlanVersion());
        target.setStatus(source.getStatus());
        target.setAmount(source.getAmount());
        target.setTerm(source.getTerm());
        target.setInterestRate(source.getInterestRate());
        target.setFeeAmount(source.getFeeAmount());
        target.setTaxAmount(source.getTaxAmount());
        target.setTotalAmount(source.getTotalAmount());
        target.setCurrency(source.getCurrency());
        target.setExpireTime(source.getExpireTime());
        target.setRepaymentPreview(copy(source.getRepaymentPreview()).stream().map(this::toScheduleVo).toList());
        return target;
    }

    private AppRepayScheduleVo toScheduleVo(RemoteRepayScheduleVo source) {
        AppRepayScheduleVo target = new AppRepayScheduleVo();
        target.setPeriod(source.getPeriod());
        target.setDueDate(source.getDueDate());
        target.setPrincipal(source.getPrincipal());
        target.setInterest(source.getInterest());
        target.setFee(source.getFee());
        target.setTax(source.getTax());
        target.setOverdueFee(source.getOverdueFee());
        target.setPaidPrincipal(source.getPaidPrincipal());
        target.setPaidInterest(source.getPaidInterest());
        target.setPaidFee(source.getPaidFee());
        target.setPaidTax(source.getPaidTax());
        target.setRemainAmount(source.getRemainAmount());
        target.setBizStatus(source.getBizStatus());
        target.setSettleDate(source.getSettleDate());
        return target;
    }

    private AppIdentityVerificationVo toIdentityVo(RemoteIdentityVerificationVo source) {
        AppIdentityVerificationVo target = new AppIdentityVerificationVo();
        target.setVerificationRequestId(source.getVerificationRequestId());
        target.setMallOrderNo(source.getMallOrderNo());
        target.setCreditApplyNo(source.getCreditApplyNo());
        target.setVerificationType(source.getVerificationType());
        target.setStatus(source.getStatus());
        target.setProvider(source.getProvider());
        target.setScore(source.getScore());
        target.setThreshold(source.getThreshold());
        target.setThresholdVersion(source.getThresholdVersion());
        target.setProviderVersion(source.getProviderVersion());
        target.setManualReviewStatus(source.getManualReviewStatus());
        target.setValidFlag(source.getValidFlag());
        target.setDuplicated(source.getDuplicated());
        target.setKycStatus(source.getKycStatus());
        target.setFailureCode(source.getFailureCode());
        target.setActionUrl(source.getActionUrl());
        target.setCaptureResourceRef(source.getCaptureResourceRef());
        target.setCaptureSha256(source.getCaptureSha256());
        target.setOcrFields(copy(source.getOcrFields()).stream().map(this::toOcrFieldVo).toList());
        target.setExpireTime(source.getExpireTime());
        target.setCompletedTime(source.getCompletedTime());
        target.setVersion(source.getVersion());
        return target;
    }

    private AppIdentityOcrFieldVo toOcrFieldVo(RemoteIdentityOcrFieldVo source) {
        AppIdentityOcrFieldVo target = new AppIdentityOcrFieldVo();
        target.setFieldName(source.getFieldName());
        target.setFieldValue(source.getFieldValue());
        target.setConfidence(source.getConfidence());
        return target;
    }

    private AppInstallmentActionVo actionResult(String requestId, RemoteCreditActionVo result) {
        if (result == null || StringUtils.isNotBlank(result.getActionRequestId())
            && !requestId.equals(result.getActionRequestId())) {
            throw new ServiceException("credit操作回执为空或请求号不匹配,请按原请求号恢复");
        }
        AppInstallmentActionVo vo = new AppInstallmentActionVo();
        vo.setActionRequestId(result.getActionRequestId());
        vo.setReceiptNo(result.getReceiptNo());
        vo.setStatus(result.getStatus());
        vo.setActionType(result.getActionType());
        vo.setReason(result.getReason());
        vo.setRequestHash(result.getRequestHash());
        vo.setFinishedTime(result.getFinishedTime());
        vo.setContractId(result.getContractId());
        vo.setPreviousContractVersion(result.getPreviousContractVersion());
        vo.setContractVersion(result.getContractVersion());
        vo.setContentResourceRef(result.getContentResourceRef());
        vo.setRiskDecisionId(result.getRiskDecisionId());
        vo.setReassessmentDecisionId(result.getReassessmentDecisionId());
        vo.setReassessmentRequestId(result.getReassessmentRequestId());
        vo.setItemCode(result.getItemCode());
        vo.setRiskResult(result.getRiskResult());
        vo.setReviewStatus(result.getReviewStatus());
        return vo;
    }

    private void validateEvidence(AppIdentityVerificationStartBo bo) {
        if ("OCR".equals(bo.getVerificationType())) {
            if (StringUtils.isBlank(bo.getEvidenceResourceRef()) || StringUtils.isBlank(bo.getEvidenceSha256())
                || StringUtils.isBlank(bo.getDocumentHash())) {
                throw new ServiceException("documents: OCR必须提供受控影像引用、证据摘要和证件指纹");
            }
        }
        if (StringUtils.isNotBlank(bo.getEvidenceResourceRef())
            && !bo.getEvidenceResourceRef().matches("^oss://[^\\s]+$")) {
            throw new ServiceException("evidenceResourceRef: 仅支持oss://受控对象引用");
        }
        if (StringUtils.isNotBlank(bo.getEvidenceResourceRef()) && StringUtils.isBlank(bo.getEvidenceSha256())) {
            throw new ServiceException("evidenceSha256: 使用影像引用时必须提供证据摘要");
        }
    }

    private String requireCreditApplyNo(MallOrder order) {
        if (StringUtils.isBlank(order.getCreditApplyNo())) {
            throw new ServiceException("订单缺少原授信申请编号,无法继续分期旅程");
        }
        return order.getCreditApplyNo();
    }

    private <T> List<T> copy(List<T> source) {
        return source == null ? new ArrayList<>() : new ArrayList<>(source);
    }

    /** 当前登录客户ID,不接受请求报文传入的客户身份。 */
    Long currentUserId() {
        return LoginHelper.getUserId();
    }
}

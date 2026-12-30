package com.folypay.credit.dubbo;

import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import com.folypay.credit.api.RemoteCreditService;
import com.folypay.credit.api.domain.RemoteCreditActionBo;
import com.folypay.credit.api.domain.RemoteCreditActionVo;
import com.folypay.credit.api.domain.RemoteCreditBehaviorReceiptVo;
import com.folypay.credit.api.domain.RemoteCreditBehaviorReportBo;
import com.folypay.credit.api.domain.RemoteCreditDeviceReportBo;
import com.folypay.credit.api.domain.RemoteCreditDeviceReportResult;
import com.folypay.credit.api.domain.RemoteCreditDraftCreateBo;
import com.folypay.credit.api.domain.RemoteCreditDraftSaveBo;
import com.folypay.credit.api.domain.RemoteCreditDraftVo;
import com.folypay.credit.api.domain.RemoteCreditFormalSubmitBo;
import com.folypay.credit.api.domain.RemoteCreditGrantStateVo;
import com.folypay.credit.api.domain.RemoteCreditCancelBo;
import com.folypay.credit.api.domain.RemoteContractContentVo;
import com.folypay.credit.api.domain.RemoteCreditLine;
import com.folypay.credit.api.domain.RemoteCreditJourneyVo;
import com.folypay.credit.api.domain.RemoteIdentityVerificationBo;
import com.folypay.credit.api.domain.RemoteIdentityVerificationVo;
import com.folypay.credit.api.domain.RemoteInstallmentConsentRevokeBo;
import com.folypay.credit.api.domain.RemoteInstallmentContractSignBo;
import com.folypay.credit.api.domain.RemoteInstallmentContractRevisionBo;
import com.folypay.credit.api.domain.RemoteInstallmentIntakeBo;
import com.folypay.credit.api.domain.RemoteInstallmentPlanConfirmBo;
import com.folypay.credit.api.domain.RemoteInstallmentPaymentBo;
import com.folypay.credit.api.domain.RemoteInstallmentPaymentVo;
import com.folypay.credit.api.domain.RemoteInstallmentSupplementSubmitBo;
import com.folypay.credit.api.domain.RemoteLoanApplyBo;
import com.folypay.credit.api.domain.RemoteLoanApplyVo;
import com.folypay.credit.api.domain.RemoteLoanContract;
import com.folypay.credit.api.domain.RemoteCreditOfferConfirmBo;
import com.folypay.credit.api.domain.RemoteCreditOfferRenewBo;
import com.folypay.credit.api.domain.RemoteCreditOfferSignBo;
import com.folypay.credit.api.domain.RemoteCreditOfferSelectBo;
import com.folypay.credit.api.domain.RemoteCreditVersionVo;
import com.folypay.credit.api.domain.RemoteOrderEvidenceAssetVo;
import com.folypay.credit.api.domain.RemoteRepayPlanVo;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.credit.api.domain.apply.RemoteApplyResult;
import com.folypay.credit.domain.vo.CreditLineVo;
import com.folypay.credit.domain.vo.LoanContractVo;
import com.folypay.credit.service.ICreditApplyService;
import com.folypay.credit.service.ICreditCustomerSignalService;
import com.folypay.credit.service.ICreditIntakeService;
import com.folypay.credit.service.ICreditLineService;
import com.folypay.credit.service.ICreditRiskActionService;
import com.folypay.credit.service.IIdentityVerificationService;
import com.folypay.credit.service.IInstallmentJourneyService;
import com.folypay.credit.service.IInstallmentPaymentService;
import com.folypay.credit.service.IVersionedCreditGrantService;
import com.folypay.credit.service.ILoanApplyService;
import com.folypay.credit.service.ILoanContractService;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 信贷服务远程接口实现
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Service
@DubboService
@RequiredArgsConstructor
public class RemoteCreditServiceImpl implements RemoteCreditService {

    private final ICreditLineService creditLineService;
    private final ILoanContractService loanContractService;
    private final ICreditApplyService creditApplyService;
    private final ICreditIntakeService creditIntakeService;
    private final ICreditRiskActionService creditRiskActionService;
    private final ILoanApplyService loanApplyService;
    private final IIdentityVerificationService identityVerificationService;
    private final IInstallmentJourneyService installmentJourneyService;
    private final com.folypay.credit.service.impl.CreditOrderEvidenceService creditOrderEvidenceService;
    private final ICreditCustomerSignalService creditCustomerSignalService;

    @Autowired(required = false)
    private IInstallmentPaymentService installmentPaymentService;

    @Autowired(required = false)
    private IVersionedCreditGrantService versionedCreditGrantService;

    /**
     * ping
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public String ping() {
        return "folypay-credit 信贷服务 Dubbo 连通正常";
    }

    /**
     * get line by contract id
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public RemoteCreditLine getLineByContractId(Long creditContractId) {
        CreditLineVo vo = creditLineService.selectLineByContractId(creditContractId);
        if (vo == null) {
            return null;
        }
        RemoteCreditLine remote = new RemoteCreditLine();
        BeanUtils.copyProperties(vo, remote);
        return remote;
    }

    /**
     * get loan by bill no
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public RemoteLoanContract getLoanByBillNo(String billNo) {
        LoanContractVo vo = loanContractService.selectContractByBillNo(billNo);
        if (vo == null) {
            return null;
        }
        RemoteLoanContract remote = new RemoteLoanContract();
        BeanUtils.copyProperties(vo, remote);
        return remote;
    }

    /**
     * apply credit
     *
     * @author xiongdun
     * @since 2026/12/13
     */
    @Override
    public RemoteApplyResult applyCredit(RemoteApplyMessage message) {
        return creditIntakeService.applyCredit(message);
    }

    @Override
    public RemoteCreditActionVo executeRiskAction(RemoteCreditActionBo command) {
        return creditRiskActionService.execute(command);
    }

    @Override
    public RemoteCreditActionVo getRiskAction(String actionRequestId) {
        return creditRiskActionService.query(actionRequestId);
    }

    @Override
    public RemoteCreditActionVo cancelInstallmentCredit(RemoteCreditCancelBo request) {
        return creditApplyService.cancelInstallmentCredit(request);
    }

    @Override
    public RemoteLoanApplyVo applyLoan(RemoteLoanApplyBo request) {
        return loanApplyService.applyLoan(request);
    }

    @Override
    public RemoteLoanApplyVo getLoanApply(String mallOrderNo, String loanRequestId) {
        return loanApplyService.getLoanApply(mallOrderNo, loanRequestId);
    }

    @Override
    public RemoteCreditVersionVo createCreditDraft(RemoteCreditDraftCreateBo request) {
        return requiredVersionedGrantService().createDraft(request);
    }

    @Override
    public RemoteCreditVersionVo saveCreditDraft(RemoteCreditDraftSaveBo request) {
        return requiredVersionedGrantService().saveDraft(request);
    }

    @Override
    public RemoteCreditDraftVo getLatestCreditDraft(String mallOrderNo, Long customerUserId, String creditApplyNo) {
        return requiredVersionedGrantService().getLatestDraft(mallOrderNo, customerUserId, creditApplyNo);
    }

    @Override
    public RemoteCreditVersionVo submitCreditVersion(RemoteCreditFormalSubmitBo request) {
        return requiredVersionedGrantService().submitVersion(request);
    }

    @Override
    public RemoteCreditVersionVo getCreditVersionByRequest(String requestId, Long customerUserId,
                                                           String mallOrderNo) {
        return requiredVersionedGrantService().getVersionByRequest(requestId, customerUserId, mallOrderNo);
    }

    @Override
    public RemoteCreditGrantStateVo getCreditGrantState(String mallOrderNo, Long customerUserId) {
        return requiredVersionedGrantService().getGrantState(mallOrderNo, customerUserId);
    }

    @Override
    public RemoteCreditActionVo confirmCreditOffer(RemoteCreditOfferConfirmBo request) {
        return requiredVersionedGrantService().confirmOffer(request);
    }

    @Override
    public RemoteCreditActionVo renewCreditOffer(RemoteCreditOfferRenewBo request) {
        return requiredVersionedGrantService().renewOffer(request);
    }

    @Override
    public RemoteCreditActionVo selectCreditOffer(RemoteCreditOfferSelectBo request) {
        return requiredVersionedGrantService().selectOffer(request);
    }

    @Override
    public RemoteCreditActionVo signCreditOfferContract(RemoteCreditOfferSignBo request) {
        return requiredVersionedGrantService().signOfferContract(request);
    }

    @Override
    public RemoteCreditDeviceReportResult reportCreditDevice(RemoteCreditDeviceReportBo request) {
        return creditCustomerSignalService.reportDevice(request);
    }

    @Override
    public RemoteCreditBehaviorReceiptVo reportCreditBehaviorEvents(RemoteCreditBehaviorReportBo request) {
        return creditCustomerSignalService.reportBehaviorEvents(request);
    }

    @Override
    public RemoteApplyResult submitInstallmentIntake(RemoteInstallmentIntakeBo request) {
        return creditIntakeService.submitInstallmentIntake(request);
    }

    @Override
    public RemoteApplyResult getInstallmentIntake(String mallOrderNo, String creditApplyNo, Long customerId,
                                                  String requestId) {
        return creditIntakeService.getInstallmentIntake(mallOrderNo, creditApplyNo, customerId, requestId);
    }

    @Override
    public RemoteCreditJourneyVo getInstallmentJourney(String mallOrderNo, Long customerId) {
        return installmentJourneyService.getJourney(mallOrderNo, customerId);
    }

    @Override
    public java.util.List<RemoteOrderEvidenceAssetVo> getOrderEvidenceAssets(String mallOrderNo) {
        return creditOrderEvidenceService.getOrderEvidenceAssets(mallOrderNo);
    }

    @Override
    public RemoteIdentityVerificationVo startIdentityVerification(RemoteIdentityVerificationBo request) {
        return identityVerificationService.start(request);
    }

    @Override
    public RemoteIdentityVerificationVo getIdentityVerification(String mallOrderNo, String creditApplyNo,
                                                                Long customerId, String verificationRequestId) {
        return identityVerificationService.query(mallOrderNo, creditApplyNo, customerId, verificationRequestId);
    }

    @Override
    public RemoteIdentityVerificationVo recoverIdentityVerification(String mallOrderNo, String creditApplyNo,
                                                                    Long customerId, String verificationRequestId) {
        return identityVerificationService.recover(mallOrderNo, creditApplyNo, customerId, verificationRequestId);
    }

    @Override
    public RemoteCreditActionVo confirmInstallmentPlan(RemoteInstallmentPlanConfirmBo request) {
        return installmentJourneyService.confirmPlan(request);
    }

    @Override
    public RemoteCreditActionVo signInstallmentContract(RemoteInstallmentContractSignBo request) {
        return installmentJourneyService.signContract(request);
    }

    @Override
    public RemoteCreditActionVo requestInstallmentContractRevision(RemoteInstallmentContractRevisionBo request) {
        return installmentJourneyService.requestContractRevision(request);
    }

    @Override
    public RemoteCreditActionVo submitInstallmentSupplement(RemoteInstallmentSupplementSubmitBo request) {
        return installmentJourneyService.submitSupplement(request);
    }

    @Override
    public RemoteCreditActionVo getInstallmentSupplement(String mallOrderNo, String creditApplyNo,
                                                         Long customerId, String requestId) {
        return installmentJourneyService.getSupplement(mallOrderNo, creditApplyNo, customerId, requestId);
    }

    @Override
    public RemoteCreditActionVo revokeInstallmentConsent(RemoteInstallmentConsentRevokeBo request) {
        return installmentJourneyService.revokeConsent(request);
    }

    @Override
    public RemoteRepayPlanVo getInstallmentRepaymentPlan(String mallOrderNo, Long customerId) {
        return installmentJourneyService.getRepaymentPlan(mallOrderNo, customerId);
    }

    @Override
    public RemoteContractContentVo getInstallmentContractContent(String mallOrderNo, Long customerId,
                                                                 Long contractId, Integer contractVersion,
                                                                 boolean temporaryUrlRequired) {
        return installmentJourneyService.getContractContent(mallOrderNo, customerId, contractId, contractVersion,
            temporaryUrlRequired);
    }

    @Override
    public RemoteInstallmentPaymentVo startInstallmentPayment(RemoteInstallmentPaymentBo request) {
        return requiredPaymentService().start(request);
    }

    @Override
    public RemoteInstallmentPaymentVo getInstallmentPayment(String mallOrderNo, Long customerId, String paymentNo) {
        return requiredPaymentService().get(mallOrderNo, customerId, paymentNo);
    }

    @Override
    public RemoteInstallmentPaymentVo recoverInstallmentPayment(String mallOrderNo, Long customerId,
                                                                String paymentNo) {
        return requiredPaymentService().recover(mallOrderNo, customerId, paymentNo);
    }

    @Override
    public java.util.List<RemoteInstallmentPaymentVo> listInstallmentPayments(String mallOrderNo, Long customerId,
                                                                              String paymentType) {
        return requiredPaymentService().list(mallOrderNo, customerId, paymentType);
    }

    private IInstallmentPaymentService requiredPaymentService() {
        if (installmentPaymentService == null) {
            throw new com.folypay.common.core.exception.ServiceException("分期支付服务尚未装配");
        }
        return installmentPaymentService;
    }

    private IVersionedCreditGrantService requiredVersionedGrantService() {
        if (versionedCreditGrantService == null) {
            throw new com.folypay.common.core.exception.ServiceException("版本化授信服务尚未装配");
        }
        return versionedCreditGrantService;
    }

}

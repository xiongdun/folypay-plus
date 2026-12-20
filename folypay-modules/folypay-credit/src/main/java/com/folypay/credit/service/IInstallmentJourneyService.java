package com.folypay.credit.service;

import com.folypay.credit.api.domain.RemoteContractContentVo;
import com.folypay.credit.api.domain.RemoteCreditActionVo;
import com.folypay.credit.api.domain.RemoteCreditJourneyVo;
import com.folypay.credit.api.domain.RemoteInstallmentConsentRevokeBo;
import com.folypay.credit.api.domain.RemoteRepayPlanVo;
import com.folypay.credit.api.domain.RemoteInstallmentContractSignBo;
import com.folypay.credit.api.domain.RemoteInstallmentContractRevisionBo;
import com.folypay.credit.api.domain.RemoteInstallmentPlanConfirmBo;
import com.folypay.credit.api.domain.RemoteInstallmentSupplementSubmitBo;

/** 面向商城的credit旅程投影及方案、合同最小命令服务。 */
public interface IInstallmentJourneyService {

    RemoteCreditJourneyVo getJourney(String mallOrderNo, Long customerId);

    RemoteCreditActionVo confirmPlan(RemoteInstallmentPlanConfirmBo request);

    RemoteCreditActionVo signContract(RemoteInstallmentContractSignBo request);

    RemoteCreditActionVo requestContractRevision(RemoteInstallmentContractRevisionBo request);

    RemoteCreditActionVo submitSupplement(RemoteInstallmentSupplementSubmitBo request);

    RemoteCreditActionVo getSupplement(String mallOrderNo, String creditApplyNo, Long customerId, String requestId);

    RemoteCreditActionVo revokeConsent(RemoteInstallmentConsentRevokeBo request);

    RemoteRepayPlanVo getRepaymentPlan(String mallOrderNo, Long customerId);

    RemoteContractContentVo getContractContent(String mallOrderNo, Long customerId, Long contractId,
                                               Integer contractVersion, boolean temporaryUrlRequired);
}

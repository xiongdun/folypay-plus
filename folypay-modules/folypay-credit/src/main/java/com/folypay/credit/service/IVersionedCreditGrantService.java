package com.folypay.credit.service;

import com.folypay.credit.api.domain.RemoteCreditActionVo;
import com.folypay.credit.api.domain.RemoteCreditCancelBo;
import com.folypay.credit.api.domain.RemoteCreditDraftCreateBo;
import com.folypay.credit.api.domain.RemoteCreditDraftSaveBo;
import com.folypay.credit.api.domain.RemoteCreditDraftVo;
import com.folypay.credit.api.domain.RemoteCreditFormalSubmitBo;
import com.folypay.credit.api.domain.RemoteCreditGrantStateVo;
import com.folypay.credit.api.domain.RemoteCreditOfferConfirmBo;
import com.folypay.credit.api.domain.RemoteCreditOfferRenewBo;
import com.folypay.credit.api.domain.RemoteCreditOfferSignBo;
import com.folypay.credit.api.domain.RemoteCreditOfferSelectBo;
import com.folypay.credit.api.domain.RemoteCreditVersionVo;
import com.folypay.credit.api.domain.RemoteInstallmentPaymentBo;
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditContract;

/**
 * 版本化授信、方案确认、合同生效与额度激活的信贷应用服务。
 */
public interface IVersionedCreditGrantService {

    boolean handles(Long applyId);

    RemoteCreditVersionVo createDraft(RemoteCreditDraftCreateBo request);

    RemoteCreditVersionVo saveDraft(RemoteCreditDraftSaveBo request);

    RemoteCreditVersionVo submitVersion(RemoteCreditFormalSubmitBo request);

    RemoteCreditVersionVo getVersionByRequest(String requestId, Long customerUserId, String mallOrderNo);

    RemoteCreditDraftVo getLatestDraft(String mallOrderNo, Long customerUserId, String creditApplyNo);

    RemoteCreditGrantStateVo getGrantState(String mallOrderNo, Long customerUserId);

    RemoteCreditActionVo confirmOffer(RemoteCreditOfferConfirmBo request);

    RemoteCreditActionVo renewOffer(RemoteCreditOfferRenewBo request);

    RemoteCreditActionVo selectOffer(RemoteCreditOfferSelectBo request);

    RemoteCreditActionVo signOfferContract(RemoteCreditOfferSignBo request);

    void applyRiskResult(Long applyId, RiskResult result);

    void assertDownPaymentAllowed(CreditApply apply, CreditContract contract, RemoteInstallmentPaymentBo request);

    RemoteCreditActionVo cancelGrant(CreditApply apply, RemoteCreditCancelBo request);
}

package com.folypay.mall.credit;

import com.folypay.credit.api.RemoteCreditService;
import com.folypay.credit.api.domain.RemoteLoanApplyBo;
import com.folypay.credit.api.domain.RemoteCreditActionVo;
import com.folypay.credit.api.domain.RemoteCreditCancelBo;
import com.folypay.credit.api.domain.RemoteContractContentVo;
import com.folypay.credit.api.domain.RemoteCreditJourneyVo;
import com.folypay.credit.api.domain.RemoteIdentityVerificationBo;
import com.folypay.credit.api.domain.RemoteIdentityVerificationVo;
import com.folypay.credit.api.domain.RemoteInstallmentConsentRevokeBo;
import com.folypay.credit.api.domain.RemoteInstallmentContractRevisionBo;
import com.folypay.credit.api.domain.RemoteInstallmentContractSignBo;
import com.folypay.credit.api.domain.RemoteInstallmentIntakeBo;
import com.folypay.credit.api.domain.RemoteInstallmentPlanConfirmBo;
import com.folypay.credit.api.domain.RemoteInstallmentPaymentBo;
import com.folypay.credit.api.domain.RemoteInstallmentPaymentVo;
import com.folypay.credit.api.domain.RemoteInstallmentSupplementSubmitBo;
import com.folypay.credit.api.domain.RemoteLoanApplyVo;
import com.folypay.credit.api.domain.RemoteCreditBehaviorReceiptVo;
import com.folypay.credit.api.domain.RemoteCreditBehaviorReportBo;
import com.folypay.credit.api.domain.RemoteCreditDeviceReportBo;
import com.folypay.credit.api.domain.RemoteCreditDeviceReportResult;
import com.folypay.credit.api.domain.RemoteCreditDraftCreateBo;
import com.folypay.credit.api.domain.RemoteCreditDraftSaveBo;
import com.folypay.credit.api.domain.RemoteCreditDraftVo;
import com.folypay.credit.api.domain.RemoteCreditFormalSubmitBo;
import com.folypay.credit.api.domain.RemoteCreditGrantStateVo;
import com.folypay.credit.api.domain.RemoteCreditOfferConfirmBo;
import com.folypay.credit.api.domain.RemoteCreditOfferRenewBo;
import com.folypay.credit.api.domain.RemoteCreditOfferSignBo;
import com.folypay.credit.api.domain.RemoteCreditVersionVo;
import com.folypay.credit.api.domain.RemoteRepayPlanVo;
import com.folypay.credit.api.domain.apply.ApplyHeader;
import com.folypay.credit.api.domain.apply.ApplyInfo;
import com.folypay.credit.api.domain.apply.CustomerBasicInfo;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.credit.api.domain.apply.RemoteApplyResult;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.bo.AppOrderCreateBo;
import com.folypay.mall.domain.vo.MallGoodsVo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.stereotype.Service;

/**
 * 商城调用信贷服务的分期联动客户端。
 *
 * @author xiongdun
 * @since 2026/12/18
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MallCreditService {

    /**
     * credit 侧保存完整资料/草稿涉及多表持久化，支付创建/查单还会同步调用最长 20 秒的渠道 HTTP；
     * 消费端超时需覆盖远端请求超时与本地事务提交，否则客户端先超时并报 RPC 异常。
     */
    @DubboReference(check = false, timeout = 30000, retries = 0)
    private RemoteCreditService remoteCreditService;

    /** 只读查询订单关联的证件、活体/人脸与签名证据摘要，供门店与后台影像目录聚合。 */
    public java.util.List<com.folypay.credit.api.domain.RemoteOrderEvidenceAssetVo> getOrderEvidenceAssets(
        String mallOrderNo) {
        return remoteCreditService.getOrderEvidenceAssets(mallOrderNo);
    }

    /**
     * 分期下单后发起授信进件, 返回授信申请编号
     */
    public String applyInstallmentCredit(MallOrder order, AppOrderCreateBo bo, MallGoodsVo goods) {
        RemoteApplyMessage message = new RemoteApplyMessage();

        ApplyHeader header = new ApplyHeader();
        // 门店代客下单以稳定业务请求号作为授信幂等键，避免本地回滚后重试重复进件。
        String requestNo = StringUtils.isNotBlank(order.getStoreRequestId())
            ? "STORE:" + order.getStoreId() + ":" + order.getStoreRequestId() : order.getOrderNo();
        header.setSeqNo(requestNo);
        header.setPartnerReqNo(requestNo);
        header.setChannel("MALL");
        message.setHeader(header);

        ApplyInfo applyInfo = new ApplyInfo();
        applyInfo.setApplyAmount(order.getInstallmentAmount());
        applyInfo.setCurrency(order.getCurrency());
        applyInfo.setApplyTerm(order.getInstallmentTerm());
        applyInfo.setPurpose("分期购买");
        applyInfo.setDownPayment(order.getDownPayment());
        applyInfo.setGoodsPrice(order.getTotalAmount());
        applyInfo.setGoodsId(goods != null ? goods.getGoodsId() : null);
        applyInfo.setGoodsName(goods != null ? goods.getNameEs() : null);
        applyInfo.setMallOrderNo(order.getOrderNo());
        message.setApplyInfo(applyInfo);

        CustomerBasicInfo customer = new CustomerBasicInfo();
        customer.setDocumentType(bo.getDocumentType());
        customer.setDocumentNumber(bo.getDocumentNumber());
        customer.setCustomerName(bo.getContactName());
        customer.setMobile(bo.getContactPhone());
        customer.setLang("es");
        message.setCustomerInfo(customer);

        RemoteApplyResult result = remoteCreditService.applyCredit(message);
        return result != null ? result.getApplyNo() : null;
    }

    /**
     * 门店确认交付后发起或恢复用信，返回当前真实状态。
     */
    public RemoteLoanApplyVo applyInstallmentLoan(MallOrder order) {
        RemoteLoanApplyBo request = new RemoteLoanApplyBo();
        request.setCreditContractNo(order.getCreditContractNo());
        request.setMallOrderNo(order.getOrderNo());
        request.setLoanRequestId(order.getLoanRequestId());
        request.setLoanAmount(order.getInstallmentAmount());
        request.setTerm(order.getInstallmentTerm());
        return remoteCreditService.applyLoan(request);
    }

    /**
     * 取消分期订单对应的授信，使用订单上的稳定请求号保持幂等。
     */
    public RemoteCreditActionVo cancelInstallmentCredit(MallOrder order) {
        RemoteCreditCancelBo request = new RemoteCreditCancelBo();
        request.setMallOrderNo(order.getOrderNo());
        request.setRequestId(order.getCreditCancelRequestId());
        request.setReason(order.getCancelReason());
        return remoteCreditService.cancelInstallmentCredit(request);
    }

    /**
     * 按订单号和用信请求号只读查询同一用信事实。
     */
    public RemoteLoanApplyVo queryInstallmentLoan(MallOrder order) {
        return remoteCreditService.getLoanApply(order.getOrderNo(), order.getLoanRequestId());
    }

    /**
     * 按既有申请幂等补全正式资料,不调用新建进件接口。
     */
    public RemoteApplyResult submitInstallmentIntake(RemoteInstallmentIntakeBo request) {
        return remoteCreditService.submitInstallmentIntake(request);
    }

    /**
     * 按原requestId查询正式提交事实,用于响应超时恢复。
     */
    public RemoteApplyResult getInstallmentIntake(String orderNo, String creditApplyNo,
                                                   Long customerId, String requestId) {
        return remoteCreditService.getInstallmentIntake(orderNo, creditApplyNo, customerId, requestId);
    }

    /** 创建版本化授信草稿；只保存资料，最终风控由正式提交触发。 */
    public RemoteCreditVersionVo createCreditDraft(RemoteCreditDraftCreateBo request) {
        return remoteCreditService.createCreditDraft(request);
    }

    /** 保存可编辑草稿的新版本，不覆盖已冻结版本。 */
    public RemoteCreditVersionVo saveCreditDraft(RemoteCreditDraftSaveBo request) {
        return remoteCreditService.saveCreditDraft(request);
    }

    /** 查询最新的可编辑草稿，供客户返回页面时恢复资料。 */
    public RemoteCreditDraftVo getLatestCreditDraft(String orderNo, Long customerUserId, String creditApplyNo) {
        return remoteCreditService.getLatestCreditDraft(orderNo, customerUserId, creditApplyNo);
    }

    /** 正式提交并冻结一个版本，只对该版本启动最终风控。 */
    public RemoteCreditVersionVo submitCreditVersion(RemoteCreditFormalSubmitBo request) {
        return remoteCreditService.submitCreditVersion(request);
    }

    /** 按正式提交请求号恢复版本回执。 */
    public RemoteCreditVersionVo getCreditVersionByRequest(String requestId, Long customerUserId, String mallOrderNo) {
        return remoteCreditService.getCreditVersionByRequest(requestId, customerUserId, mallOrderNo);
    }

    /** 商城校验本人订单归属后转发客户设备基础信号到信贷侧。 */
    public RemoteCreditDeviceReportResult reportCreditDevice(RemoteCreditDeviceReportBo request) {
        return remoteCreditService.reportCreditDevice(request);
    }

    /** 商城校验本人订单归属后转发行为事件批次，授权由信贷侧解析。 */
    public RemoteCreditBehaviorReceiptVo reportCreditBehaviorEvents(RemoteCreditBehaviorReportBo request) {
        return remoteCreditService.reportCreditBehaviorEvents(request);
    }

    /** 查询当前核准方案、客户确认、签署、合同和额度事实。 */
    public RemoteCreditGrantStateVo getCreditGrantState(String mallOrderNo, Long customerUserId) {
        return remoteCreditService.getCreditGrantState(mallOrderNo, customerUserId);
    }

    /** 客户本人确认当前核准方案版本。 */
    public RemoteCreditActionVo confirmCreditOffer(RemoteCreditOfferConfirmBo request) {
        return remoteCreditService.confirmCreditOffer(request);
    }

    /** 客户本人幂等重出当前过期且满足条件的方案版本。 */
    public RemoteCreditActionVo renewCreditOffer(RemoteCreditOfferRenewBo request) {
        return remoteCreditService.renewCreditOffer(request);
    }

    /** 客户本人签署已确认的核准方案对应合同。 */
    public RemoteCreditActionVo signCreditOfferContract(RemoteCreditOfferSignBo request) {
        return remoteCreditService.signCreditOfferContract(request);
    }

    /** 客户在风控通过后选择首付与期数，信贷侧生成递增版本方案。 */
    public RemoteCreditActionVo selectCreditOffer(com.folypay.credit.api.domain.RemoteCreditOfferSelectBo request) {
        return remoteCreditService.selectCreditOffer(request);
    }

    /**
     * 查询credit旅程摘要,customerId由商城登录上下文提供。
     */
    public RemoteCreditJourneyVo queryInstallmentJourney(MallOrder order, Long customerId) {
        return remoteCreditService.getInstallmentJourney(order.getOrderNo(), customerId);
    }

    /** 发起或按原请求号恢复身份验证。 */
    public RemoteIdentityVerificationVo startIdentityVerification(RemoteIdentityVerificationBo request) {
        return remoteCreditService.startIdentityVerification(request);
    }

    /** 只读查询身份验证,不主动调用供应商。 */
    public RemoteIdentityVerificationVo getIdentityVerification(String orderNo, String creditApplyNo,
                                                                Long customerId, String verificationRequestId) {
        return remoteCreditService.getIdentityVerification(orderNo, creditApplyNo, customerId, verificationRequestId);
    }

    /** 按原请求号向供应商查单恢复身份验证。 */
    public RemoteIdentityVerificationVo recoverIdentityVerification(String orderNo, String creditApplyNo,
                                                                    Long customerId, String verificationRequestId) {
        return remoteCreditService.recoverIdentityVerification(orderNo, creditApplyNo, customerId, verificationRequestId);
    }

    /** 幂等确认方案版本。 */
    public RemoteCreditActionVo submitInstallmentSupplement(RemoteInstallmentSupplementSubmitBo request) {
        return remoteCreditService.submitInstallmentSupplement(request);
    }

    /** 按原requestId只读恢复补件及重评结果。 */
    public RemoteCreditActionVo getInstallmentSupplement(String orderNo, String creditApplyNo,
                                                          Long customerId, String requestId) {
        return remoteCreditService.getInstallmentSupplement(orderNo, creditApplyNo, customerId, requestId);
    }

    public RemoteCreditActionVo confirmInstallmentPlan(RemoteInstallmentPlanConfirmBo request) {
        return remoteCreditService.confirmInstallmentPlan(request);
    }

    /** 幂等签署合同版本。 */
    public RemoteCreditActionVo signInstallmentContract(RemoteInstallmentContractSignBo request) {
        return remoteCreditService.signInstallmentContract(request);
    }

    /** 已签合同追加受控修订版本,不覆盖原签署事实。 */
    public RemoteCreditActionVo requestInstallmentContractRevision(RemoteInstallmentContractRevisionBo request) {
        return remoteCreditService.requestInstallmentContractRevision(request);
    }

    /** 幂等撤回指定类型授权,后续采集由credit最新授权门禁控制。 */
    public RemoteCreditActionVo revokeInstallmentConsent(RemoteInstallmentConsentRevokeBo request) {
        return remoteCreditService.revokeInstallmentConsent(request);
    }

    /** 查询真实借据和还款计划,未放款不生成还款中事实。 */
    public RemoteRepayPlanVo getInstallmentRepaymentPlan(String orderNo, Long customerId) {
        return remoteCreditService.getInstallmentRepaymentPlan(orderNo, customerId);
    }

    /** 按合同版本读取受控引用或短期下载地址。 */
    public RemoteContractContentVo getInstallmentContractContent(String orderNo, Long customerId,
                                                                 Long contractId, Integer contractVersion,
                                                                 boolean temporaryUrlRequired) {
        return remoteCreditService.getInstallmentContractContent(orderNo, customerId, contractId,
            contractVersion, temporaryUrlRequired);
    }

    /** 发起或幂等恢复首付/还款支付交易。 */
    public RemoteInstallmentPaymentVo startInstallmentPayment(RemoteInstallmentPaymentBo request) {
        return remoteCreditService.startInstallmentPayment(request);
    }

    /** 查询同一客户订单的本地支付状态。 */
    public RemoteInstallmentPaymentVo getInstallmentPayment(String orderNo, Long customerId, String paymentNo) {
        return remoteCreditService.getInstallmentPayment(orderNo, customerId, paymentNo);
    }

    /** 按原支付单查单恢复，不重新发起资金请求。 */
    public RemoteInstallmentPaymentVo recoverInstallmentPayment(String orderNo, Long customerId, String paymentNo) {
        return remoteCreditService.recoverInstallmentPayment(orderNo, customerId, paymentNo);
    }

    public java.util.List<RemoteInstallmentPaymentVo> listInstallmentPayments(String orderNo, Long customerId,
                                                                               String paymentType) {
        return remoteCreditService.listInstallmentPayments(orderNo, customerId, paymentType);
    }

}

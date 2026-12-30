package com.folypay.credit.api;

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
import com.folypay.credit.api.domain.RemoteCreditOfferConfirmBo;
import com.folypay.credit.api.domain.RemoteCreditOfferRenewBo;
import com.folypay.credit.api.domain.RemoteCreditOfferSignBo;
import com.folypay.credit.api.domain.RemoteCreditOfferSelectBo;
import com.folypay.credit.api.domain.RemoteCreditVersionVo;
import com.folypay.credit.api.domain.RemoteLoanApplyBo;
import com.folypay.credit.api.domain.RemoteLoanApplyVo;
import com.folypay.credit.api.domain.RemoteLoanContract;
import com.folypay.credit.api.domain.RemoteOrderEvidenceAssetVo;
import com.folypay.credit.api.domain.RemoteRepayPlanVo;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.credit.api.domain.apply.RemoteApplyResult;
import com.folypay.common.core.exception.ServiceException;

/**
 * 信贷服务远程接口
 *
 * 预留 Dubbo 契约, 后续在此定义跨服务调用的远程方法, 并由 credit 服务的 dubbo 包实现
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface RemoteCreditService {

    /**
     * 服务连通性检测
     *
     * @return 服务标识与状态信息
     */
    String ping();

    /**
     * 根据授信合同ID查询额度账户
     *
     * @param creditContractId 授信合同ID
     * @return 额度账户信息
     */
    RemoteCreditLine getLineByContractId(Long creditContractId);

    /**
     * 根据借据编号查询用信合同(借据)
     *
     * @param billNo 借据编号
     * @return 用信合同信息
     */
    RemoteLoanContract getLoanByBillNo(String billNo);

    /**
     * 授信申请进件受理
     *
     * @param message 进件报文(报文头/申请要素/客户/地址/工作/银行/影像/设备/征信)
     * @return 受理结果(applyNo/customerId/applyId/受理状态)
     */
    RemoteApplyResult applyCredit(RemoteApplyMessage message);

    /**
     * 幂等执行风险处置；重复请求返回原回执，不重复产生额度流水或催收记录。
     *
     * @param command 处置命令
     * @return 执行回执，拒绝时状态为 REJECTED
     */
    RemoteCreditActionVo executeRiskAction(RemoteCreditActionBo command);

    /** 按原处置请求号查询执行状态，用于超时恢复和对账。 */
    RemoteCreditActionVo getRiskAction(String actionRequestId);

    /**
     * 按商城订单号和取消请求号幂等取消分期授信。
     *
     * @param request 取消请求(商城订单号/取消请求号/原因)
     * @return 取消回执；申请不存在时返回无需处理的成功结果
     */
    RemoteCreditActionVo cancelInstallmentCredit(RemoteCreditCancelBo request);

    /**
     * 用信申请(商城分期交付触发)
     *
     * @param request 用信请求(授信合同号/商城订单号/用信金额/期数)
     * @return 受理结果(用信申请ID/借据编号/受理状态)
     */
    RemoteLoanApplyVo applyLoan(RemoteLoanApplyBo request);

    /**
     * 按商城订单号和用信请求号查询同一用信事实，不创建申请或触发放款。
     *
     * @param mallOrderNo 商城订单编号
     * @param loanRequestId 用信请求编号
     * @return 当前用信状态；不存在时返回 NOT_FOUND
     */
    RemoteLoanApplyVo getLoanApply(String mallOrderNo, String loanRequestId);

    /**
     * 为商城订单创建版本化授信草稿。只保存资料，不触发最终风控。
     *
     * @param request 商城客户账户、订单与初始申请资料
     * @return 申请号、首版版本号和内部客户ID
     */
    default RemoteCreditVersionVo createCreditDraft(RemoteCreditDraftCreateBo request) throws ServiceException {
        throw new UnsupportedOperationException("Versioned credit draft is not implemented");
    }

    /**
     * 保存新的可编辑草稿版本，不覆盖正式冻结版本，不触发最终风控。
     *
     * @param request 商城客户、订单、申请号与新版资料
     * @return 新草稿版本回执
     */
    default RemoteCreditVersionVo saveCreditDraft(RemoteCreditDraftSaveBo request) throws ServiceException {
        throw new UnsupportedOperationException("Versioned credit draft save is not implemented");
    }

    /**
     * 正式提交指定草稿版本并冻结；只对当前有效版本启动最终风控。
     *
     * @param request 正式请求号、版本、归属和完整资料
     * @return 冻结受理回执；同请求同内容可幂等恢复
     */
    default RemoteCreditVersionVo submitCreditVersion(RemoteCreditFormalSubmitBo request) throws ServiceException {
        throw new UnsupportedOperationException("Versioned credit formal submit is not implemented");
    }

    /**
     * 查询当前申请最新的可编辑草稿及完整资料；非草稿状态返回空。
     *
     * @param mallOrderNo 商城订单号
     * @param customerUserId 商城登录客户账户ID
     * @param creditApplyNo 授信申请号
     * @return 最新草稿；不存在或当前版本不可编辑时返回 null
     */
    default RemoteCreditDraftVo getLatestCreditDraft(String mallOrderNo, Long customerUserId,
                                                     String creditApplyNo) throws ServiceException {
        throw new UnsupportedOperationException("Versioned credit draft query is not implemented");
    }

    /**
     * 按正式请求号恢复版本化授信提交结果，不重新提交或重新决策。
     *
     * @param requestId 正式提交请求号
     * @param customerUserId 商城登录客户账户ID
     * @param mallOrderNo 商城订单号
     * @return 原版本回执；不存在时返回 null
     */
    default RemoteCreditVersionVo getCreditVersionByRequest(String requestId, Long customerUserId,
                                                            String mallOrderNo) throws ServiceException {
        throw new UnsupportedOperationException("Versioned credit version query is not implemented");
    }

    /**
     * 查询当前核准方案、版本、客户确认、签署、合同及额度状态。
     *
     * @param mallOrderNo 商城订单号
     * @param customerUserId 商城登录客户账户ID
     * @return 当前只读状态；申请不存在时返回 null
     */
    default RemoteCreditGrantStateVo getCreditGrantState(String mallOrderNo, Long customerUserId) throws ServiceException {
        throw new UnsupportedOperationException("Versioned credit grant state is not implemented");
    }

    /**
     * 客户本人确认当前有效核准方案版本。
     *
     * @param request 客户会话归属的商城账户、申请、方案和版本
     * @return 确认回执；重复或并发相同结果幂等
     */
    default RemoteCreditActionVo confirmCreditOffer(RemoteCreditOfferConfirmBo request) throws ServiceException {
        throw new UnsupportedOperationException("Versioned credit offer confirmation is not implemented");
    }

    /**
     * 客户本人对可重出的过期方案幂等创建新版本；旧版本保持审计且不原地延长。
     *
     * @param request 客户归属、申请、当前方案及稳定请求号
     * @return 新版本命名的重出回执；相同请求重试返回首次结果
     */
    default RemoteCreditActionVo renewCreditOffer(RemoteCreditOfferRenewBo request) throws ServiceException {
        throw new UnsupportedOperationException("Versioned credit offer renewal is not implemented");
    }

    /**
     * 客户在风控最终通过后选择首付与期数，生成递增版本的新核准方案并替换未确认旧方案。
     *
     * @param request 客户归属、申请、首付与期数
     * @return 新方案版本回执
     */
    default RemoteCreditActionVo selectCreditOffer(RemoteCreditOfferSelectBo request) throws ServiceException {
        throw new UnsupportedOperationException("Credit offer selection is not implemented");
    }

    /**
     * 客户本人签署已确认方案对应合同；签署成功后合同生效并激活额度。
     *
     * @param request 客户归属、方案版本、合同版本和受控签署证据
     * @return 生效回执；重复签署返回原生效结果
     */
    default RemoteCreditActionVo signCreditOfferContract(RemoteCreditOfferSignBo request) throws ServiceException {
        throw new UnsupportedOperationException("Versioned credit offer signing is not implemented");
    }

    /** 由商城校验订单归属后上报客户设备基础信号，信贷侧再次校验申请归属并保存。 */
    default RemoteCreditDeviceReportResult reportCreditDevice(RemoteCreditDeviceReportBo request) {
        throw new UnsupportedOperationException("Credit device signal report is not implemented");
    }

    /** 由商城校验订单归属后上报客户行为事件批次，信贷侧解析有效行为授权并幂等落库。 */
    default RemoteCreditBehaviorReceiptVo reportCreditBehaviorEvents(RemoteCreditBehaviorReportBo request) {
        throw new UnsupportedOperationException("Credit behavior event report is not implemented");
    }

    /** 按既有申请幂等补全正式资料，不创建第二份客户、申请或风险请求。 */
    default RemoteApplyResult submitInstallmentIntake(RemoteInstallmentIntakeBo request) {
        throw new UnsupportedOperationException("Installment intake is not implemented");
    }

    /** 按原requestId查询正式提交事实，用于响应超时恢复。 */
    default RemoteApplyResult getInstallmentIntake(String mallOrderNo, String creditApplyNo, Long customerId,
                                                   String requestId) {
        throw new UnsupportedOperationException("Installment intake is not implemented");
    }

    /**
     * 查询订单归属客户的credit旅程摘要。默认方法仅为兼容既有离线契约实现，生产提供方必须覆写。
     */
    default RemoteCreditJourneyVo getInstallmentJourney(String mallOrderNo, Long customerId) {
        throw new UnsupportedOperationException("Installment journey is not implemented");
    }

    /** 以稳定请求号发起身份验证；重复请求返回当前状态，不改变供应商验证单。 */
    default RemoteIdentityVerificationVo startIdentityVerification(RemoteIdentityVerificationBo request)
        throws ServiceException {
        throw new UnsupportedOperationException("Identity verification is not implemented");
    }

    /** 按原请求号查询并校验订单、申请和客户归属，不主动调用供应商。 */
    default RemoteIdentityVerificationVo getIdentityVerification(String mallOrderNo, String creditApplyNo,
                                                                 Long customerId, String verificationRequestId)
        throws ServiceException {
        throw new UnsupportedOperationException("Identity verification is not implemented");
    }

    /** 按原请求号向所选供应商查单并恢复本地结果，不重新发起验证。 */
    default RemoteIdentityVerificationVo recoverIdentityVerification(String mallOrderNo, String creditApplyNo,
                                                                     Long customerId, String verificationRequestId)
        throws ServiceException {
        throw new UnsupportedOperationException("Identity verification is not implemented");
    }

    /** 幂等确认指定方案版本。 */
    default RemoteCreditActionVo confirmInstallmentPlan(RemoteInstallmentPlanConfirmBo request) {
        throw new UnsupportedOperationException("Installment plan confirmation is not implemented");
    }

    /** 幂等签署指定合同版本，已签事实不允许普通覆盖。 */
    default RemoteCreditActionVo signInstallmentContract(RemoteInstallmentContractSignBo request) {
        throw new UnsupportedOperationException("Installment contract signing is not implemented");
    }

    /** 已签合同追加修订版本，原签署事实与内容引用保持不变。 */
    default RemoteCreditActionVo requestInstallmentContractRevision(RemoteInstallmentContractRevisionBo request) {
        throw new UnsupportedOperationException("Contract revision is not implemented");
    }

    /** 提交当前风险补件项并关联原决策重评，不使用身份验证命令。 */
    default RemoteCreditActionVo submitInstallmentSupplement(RemoteInstallmentSupplementSubmitBo request) {
        throw new UnsupportedOperationException("Installment supplement submission is not implemented");
    }

    /** 按原补件requestId查询本地及风险重评状态，不重复发起重评。 */
    default RemoteCreditActionVo getInstallmentSupplement(String mallOrderNo, String creditApplyNo,
                                                          Long customerId, String requestId) {
        throw new UnsupportedOperationException("Installment supplement query is not implemented");
    }

    /** 撤回当前申请指定类型的最新授权，后续采集和验证立即受门禁。 */
    default RemoteCreditActionVo revokeInstallmentConsent(RemoteInstallmentConsentRevokeBo request) {
        throw new UnsupportedOperationException("Consent revocation is not implemented");
    }

    /** 查询实际借据及还款计划；未放款返回NOT_DISBURSED和空计划。 */
    default RemoteRepayPlanVo getInstallmentRepaymentPlan(String mallOrderNo, Long customerId) {
        throw new UnsupportedOperationException("Repayment projection is not implemented");
    }

    /** 按合同版本读取受控引用，或在归属校验后创建短期下载URL。 */
    default RemoteContractContentVo getInstallmentContractContent(String mallOrderNo, Long customerId,
                                                                  Long contractId, Integer contractVersion,
                                                                  boolean temporaryUrlRequired) {
        throw new UnsupportedOperationException("Contract content access is not implemented");
    }

    /** 由商城校验客户订单归属后发起首付/还款交易；受理只返回等待支付或处理中，不直接显示成功。 */
    default RemoteInstallmentPaymentVo startInstallmentPayment(RemoteInstallmentPaymentBo request) {
        throw new UnsupportedOperationException("Installment payment is not implemented");
    }

    /** 按支付单号查询同一客户/订单归属的本地状态，不主动调用渠道。 */
    default RemoteInstallmentPaymentVo getInstallmentPayment(String mallOrderNo, Long customerId, String paymentNo) {
        throw new UnsupportedOperationException("Installment payment query is not implemented");
    }

    /** 外部返回或刷新后按原支付单查单恢复，不重发资金请求。 */
    default RemoteInstallmentPaymentVo recoverInstallmentPayment(String mallOrderNo, Long customerId, String paymentNo) {
        throw new UnsupportedOperationException("Installment payment recovery is not implemented");
    }

    /** 只读返回订单关联的证件照、活体/人脸与签名证据摘要，模拟占位与缺失项标记为不可用。 */
    default java.util.List<RemoteOrderEvidenceAssetVo> getOrderEvidenceAssets(String mallOrderNo) {
        throw new UnsupportedOperationException("Order evidence assets is not implemented");
    }

    /** 查询同一客户订单下全部首付/还款支付状态，按最新优先。 */
    default java.util.List<RemoteInstallmentPaymentVo> listInstallmentPayments(String mallOrderNo, Long customerId,
                                                                                String paymentType) {
        throw new UnsupportedOperationException("Installment payment list is not implemented");
    }

}

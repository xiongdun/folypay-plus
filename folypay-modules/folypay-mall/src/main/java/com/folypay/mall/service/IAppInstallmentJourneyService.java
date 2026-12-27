package com.folypay.mall.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.credit.api.domain.RemoteCreditBehaviorReceiptVo;
import com.folypay.credit.api.domain.RemoteCreditDeviceReportResult;
import com.folypay.mall.domain.bo.AppCreditBehaviorReportBo;
import com.folypay.mall.domain.bo.AppCreditDeviceReportBo;
import com.folypay.mall.domain.bo.AppIdentityVerificationStartBo;
import com.folypay.mall.domain.bo.AppInstallmentConsentRevokeBo;
import com.folypay.mall.domain.bo.AppInstallmentContractReviseBo;
import com.folypay.mall.domain.bo.AppInstallmentContractSignBo;
import com.folypay.mall.domain.bo.AppInstallmentPlanConfirmBo;
import com.folypay.mall.domain.bo.AppInstallmentPaymentBo;
import com.folypay.mall.domain.bo.AppInstallmentSupplementSubmitBo;
import com.folypay.mall.domain.vo.AppContractContentVo;
import com.folypay.mall.domain.vo.AppIdentityVerificationVo;
import com.folypay.mall.domain.vo.AppInstallmentActionVo;
import com.folypay.mall.domain.vo.AppInstallmentJourneyVo;
import com.folypay.mall.domain.vo.AppInstallmentListItemVo;
import com.folypay.mall.domain.vo.AppInstallmentPaymentVo;
import com.folypay.mall.domain.vo.AppRepayPlanVo;

import java.util.List;

/**
 * 客户分期旅程编排服务
 *
 * @author xiongdun
 * @since 2026/12/19
 */
public interface IAppInstallmentJourneyService {

    /** 分页查询当前客户的分期订单,不跨客户或混入现金订单。 */
    PageResult<AppInstallmentListItemVo> queryMyPage(PageQuery pageQuery);

    /** 聚合当前客户订单和credit摘要。 */
    AppInstallmentJourneyVo getJourney(String orderNo);

    /** 发起或按原请求号恢复身份验证。 */
    AppIdentityVerificationVo startIdentity(String orderNo, AppIdentityVerificationStartBo bo);

    /** 查询身份验证当前状态。 */
    AppIdentityVerificationVo getIdentity(String orderNo, String verificationRequestId);

    /** 按原请求号向供应商查单恢复身份验证。 */
    AppIdentityVerificationVo recoverIdentity(String orderNo, String verificationRequestId);

    /** 提交当前风险补件并关联原申请重评。 */
    AppInstallmentActionVo submitSupplement(String orderNo, AppInstallmentSupplementSubmitBo bo);

    /** 按原requestId只读恢复补件及重评状态。 */
    AppInstallmentActionVo getSupplement(String orderNo, String requestId);

    /** 幂等确认当前方案版本。 */
    AppInstallmentActionVo confirmPlan(String orderNo, AppInstallmentPlanConfirmBo bo);

    /** 幂等签署当前合同版本。 */
    AppInstallmentActionVo signContract(String orderNo, AppInstallmentContractSignBo bo);

    /** 已签合同追加受控修订版本,不覆盖历史签署事实。 */
    AppInstallmentActionVo reviseContract(String orderNo, AppInstallmentContractReviseBo bo);

    /** 幂等撤回指定类型授权。 */
    AppInstallmentActionVo revokeConsent(String orderNo, AppInstallmentConsentRevokeBo bo);

    /** 查询本人订单的真实借据和还款计划。 */
    AppRepayPlanVo getRepaymentPlan(String orderNo);

    /** 为本人订单发起首付，重复requestId返回首次交易当前状态。 */
    AppInstallmentPaymentVo startDownPayment(String orderNo, AppInstallmentPaymentBo bo);

    /** 为本人已放款借据发起还款，返回支付页/SPEI指令/OXXO参考号或真实状态。 */
    AppInstallmentPaymentVo startRepayment(String orderNo, AppInstallmentPaymentBo bo);

    /** 只查本地支付状态，不在GET中发新资金请求。 */
    AppInstallmentPaymentVo getPayment(String orderNo, String paymentNo);

    /** 外部支付页返回/刷新后按原支付单查单恢复。 */
    AppInstallmentPaymentVo recoverPayment(String orderNo, String paymentNo);

    /** 查询本人订单的服务端支付状态列表。 */
    List<AppInstallmentPaymentVo> listPayments(String orderNo, String paymentType);

    /** 查询本人合同的受控引用或短期下载地址。 */
    AppContractContentVo getContractContent(String orderNo, Long contractId, Integer contractVersion,
                                            boolean temporaryUrlRequired);

    /** 校验本人订单归属并转发设备基础信号到信贷侧。 */
    RemoteCreditDeviceReportResult reportDevice(String orderNo, AppCreditDeviceReportBo bo);

    /** 校验本人订单归属并转发行为事件批次到信贷侧，授权由信贷侧解析。 */
    RemoteCreditBehaviorReceiptVo reportBehaviorEvents(String orderNo, AppCreditBehaviorReportBo bo);
}

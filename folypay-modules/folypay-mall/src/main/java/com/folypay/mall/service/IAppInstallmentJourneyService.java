package com.folypay.mall.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.mall.domain.bo.AppIdentityVerificationStartBo;
import com.folypay.mall.domain.bo.AppInstallmentConsentRevokeBo;
import com.folypay.mall.domain.bo.AppInstallmentContractReviseBo;
import com.folypay.mall.domain.bo.AppInstallmentContractSignBo;
import com.folypay.mall.domain.bo.AppInstallmentPlanConfirmBo;
import com.folypay.mall.domain.bo.AppInstallmentSupplementSubmitBo;
import com.folypay.mall.domain.vo.AppContractContentVo;
import com.folypay.mall.domain.vo.AppIdentityVerificationVo;
import com.folypay.mall.domain.vo.AppInstallmentActionVo;
import com.folypay.mall.domain.vo.AppInstallmentJourneyVo;
import com.folypay.mall.domain.vo.AppInstallmentListItemVo;
import com.folypay.mall.domain.vo.AppRepayPlanVo;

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

    /** 查询本人合同的受控引用或短期下载地址。 */
    AppContractContentVo getContractContent(String orderNo, Long contractId, Integer contractVersion,
                                            boolean temporaryUrlRequired);
}

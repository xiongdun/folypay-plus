package com.folypay.credit.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.credit.domain.vo.CreditPaymentReconActionVo;
import com.folypay.credit.domain.vo.CreditPaymentReconBatchVo;
import com.folypay.credit.domain.vo.CreditPaymentReconDiffVo;

import java.time.LocalDate;
import java.util.List;

/** 渠道与本地每日对账、差异分类及双人批准的前置恢复。 */
public interface IPaymentReconciliationService {

    CreditPaymentReconBatchVo reconcile(String channel, String merchantId, LocalDate businessDate,
                                        String timezone, String paymentType);

    /** 按批准业务日枚举已启用路由与交易类型，部分失败不阻断其他范围。 */
    int reconcileDaily(LocalDate businessDate);

    int recoverApprovedDiffs(int batchSize);

    PageResult<CreditPaymentReconBatchVo> queryBatches(String status, PageQuery pageQuery);

    List<CreditPaymentReconDiffVo> listDiffs(Long batchId, String status);

    List<CreditPaymentReconActionVo> listActions(Long diffId);

    CreditPaymentReconDiffVo requestRecovery(Long diffId, String requestId, String operator);

    CreditPaymentReconDiffVo reviewRecovery(Long diffId, String approvalRequestId, String approver,
                                            boolean approve, String note);

    /** 记录授权人工核对结论，不直接修改支付交易、借据、额度或还款表。 */
    CreditPaymentReconDiffVo resolveManually(Long diffId, String requestId, String operator, String conclusion);
}

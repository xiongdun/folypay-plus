package com.folypay.credit.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.credit.core.payment.PaymentChannelResponse;
import com.folypay.credit.domain.bo.PaymentCreateBo;
import com.folypay.credit.domain.vo.CreditPaymentAttemptVo;
import com.folypay.credit.domain.vo.CreditPaymentEventVo;
import com.folypay.credit.domain.vo.CreditPaymentOrderVo;

import java.util.List;

/** 首付、放款、还款统一支付应用服务。 */
public interface IPaymentApplicationService {

    /** 幂等创建交易并在本地事务外调用已启用渠道；受理不会被标记成资金成功。 */
    CreditPaymentOrderVo create(PaymentCreateBo bo);

    CreditPaymentOrderVo getById(Long paymentOrderId);

    CreditPaymentOrderVo getByPaymentNo(String paymentNo);

    CreditPaymentOrderVo getByBusinessRequest(String paymentType, String businessRequestNo);

    PageResult<CreditPaymentOrderVo> queryPage(String paymentType, String status, String businessNo, PageQuery pageQuery);

    List<CreditPaymentAttemptVo> listAttempts(Long paymentOrderId);

    List<CreditPaymentEventVo> listEvents(Long paymentOrderId);

    /** 按原支付交易查单并恢复，不创建第二笔渠道交易；也重试未完成的本地成功联动。 */
    CreditPaymentOrderVo recover(Long paymentOrderId);

    /** SnailJob有限批次恢复；单条失败不阻断其他交易。 */
    int recoverDue(int batchSize);

    /** 落一条技术尝试并条件更新交易，不持有外部调用事务。 */
    CreditPaymentOrderVo recordExternalResult(Long paymentOrderId, String operation, String requestNo,
                                              String requestDigest, PaymentChannelResponse response,
                                              long durationMs);

    /** 外部调用抛异常/超时时保留可恢复状态；不把技术失败当确定失败。 */
    CreditPaymentOrderVo recordUnknownResult(Long paymentOrderId, String operation, String requestNo,
                                             String requestDigest, String errorCode, String errorSummary,
                                             long durationMs);

    /** 上游主动查询支付指令（支付页/SPEI指令/OXXO参考号），不重发资金请求。 */
    CreditPaymentOrderVo refreshInstruction(Long paymentOrderId);

    /** 重试本地账务/核销/交付联动；仅在渠道最终成功后允许。 */
    CreditPaymentOrderVo retryLocalPosting(Long paymentOrderId);

    /** 受控人工恢复入口，验证证据后复用同一交易，不允许强制成功。 */
    CreditPaymentOrderVo approveReconcileRecovery(Long paymentOrderId, String operator, String approvalReference);
}

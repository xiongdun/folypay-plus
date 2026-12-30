package com.folypay.mall.api;

import com.folypay.mall.api.domain.RemoteInstallmentCreditResultBo;
import com.folypay.mall.api.domain.RemoteInstallmentDownPaymentResultBo;
import com.folypay.mall.api.domain.RemoteInstallmentLoanResultBo;
import com.folypay.mall.api.domain.RemoteInstallmentLoanSettledBo;
import com.folypay.mall.api.domain.RemoteInstallmentFileOwnershipVo;
import com.folypay.mall.api.domain.RemoteInstallmentOrderSummaryVo;

/**
 * 商城服务远程接口
 *
 * 预留 Dubbo 契约, 后续在此定义跨服务调用的远程方法, 并由 mall 服务的 dubbo 包实现
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface RemoteMallService {

    /**
     * 服务连通性检测
     *
     * @return 服务标识与状态信息
     */
    String ping();

    /**
     * 授信结果回写(credit -> mall)
     *
     * @param result 授信结果(订单号/授信申请号/授信合同号/通过或拒绝/拒绝原因)
     */
    void notifyCreditResult(RemoteInstallmentCreditResultBo result);

    /**
     * 用信(放款)结果回写(credit -> mall)
     *
     * @param result 用信结果(订单号/借据编号/成功或失败)
     */
    void notifyLoanResult(RemoteInstallmentLoanResultBo result);

    /**
     * 借据结清结果回写(credit -> mall)。只把对应还款中订单推进为已完成，幂等且不回退终态。
     *
     * @param result 结清结果(订单号/借据编号/结清时间)
     */
    default void notifyLoanSettled(RemoteInstallmentLoanSettledBo result) {
        throw new UnsupportedOperationException("Loan settled callback is not implemented");
    }

    /**
     * 首付结果回写(credit -> mall)。只保存首付事实，不因渠道受理把交付置为可交付。
     *
     * @param result 首付状态与脱敏证据摘要
     */
    default void notifyDownPaymentResult(RemoteInstallmentDownPaymentResultBo result) {
        throw new UnsupportedOperationException("Down payment result callback is not implemented");
    }

    /**
     * 管理端按订单号读取最小分期摘要；不存在返回 null，不返回客户联系方式等敏感字段。
     *
     * @param orderNo 商城订单号
     * @return 只读订单摘要
     */
    default RemoteInstallmentOrderSummaryVo getInstallmentOrderSummary(String orderNo) {
        throw new UnsupportedOperationException("Installment order summary is not implemented");
    }

    /**
     * 查询可上传客户影像的分期订单归属；订单不存在、非分期、已取消或未绑定客户时返回 null。
     * 授信草稿尚未建立时由 resource 按返回的商城客户ID临时归属，草稿建立后由 credit 旅程继续校验。
     *
     * @param orderNo 商城订单号
     * @return 仅含订单号与商城客户ID的归属信息
     */
    default RemoteInstallmentFileOwnershipVo getInstallmentFileOwnership(String orderNo) {
        throw new UnsupportedOperationException("Installment file ownership is not implemented");
    }

    /**
     * 查询可上传门店交付车辆影像的订单归属；分期或全款订单已绑定客户且未取消时返回归属信息。
     *
     * @param orderNo 商城订单号
     * @return 仅含订单号与商城客户ID的归属信息，不满足条件时返回 null
     */
    default RemoteInstallmentFileOwnershipVo getStoreEvidenceFileOwnership(String orderNo) {
        throw new UnsupportedOperationException("Store evidence file ownership is not implemented");
    }

}

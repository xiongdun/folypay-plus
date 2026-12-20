package com.folypay.mall.api;

import com.folypay.mall.api.domain.RemoteInstallmentCreditResultBo;
import com.folypay.mall.api.domain.RemoteInstallmentDownPaymentResultBo;
import com.folypay.mall.api.domain.RemoteInstallmentLoanResultBo;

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
     * 首付结果回写(credit -> mall)。只保存首付事实，不因渠道受理把交付置为可交付。
     *
     * @param result 首付状态与脱敏证据摘要
     */
    default void notifyDownPaymentResult(RemoteInstallmentDownPaymentResultBo result) {
        throw new UnsupportedOperationException("Down payment result callback is not implemented");
    }

}

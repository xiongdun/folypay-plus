package com.folypay.mall.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.mall.domain.bo.MallOrderBo;
import com.folypay.mall.domain.vo.MallOrderVo;
import com.folypay.mall.api.domain.RemoteInstallmentDownPaymentResultBo;
import com.folypay.mall.api.domain.RemoteInstallmentLoanSettledBo;

/**
 * 后台订单Service接口
 *
 * @author xiongdun
 * @since 2026/12/13
 */
public interface IMallOrderService {

    /**
     * 分页查询订单列表(含明细)
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 订单分页列表
     */
    PageResult<MallOrderVo> queryPageList(MallOrderBo bo, PageQuery pageQuery);

    /**
     * 查询订单详情(含明细)
     *
     * @param orderId 订单ID
     * @return 订单详情
     */
    MallOrderVo queryById(Long orderId);

    /**
     * 将订单标记为已完成,订单须处于待付款状态
     *
     * @param orderId 订单ID
     * @return 是否处理成功
     */
    Boolean complete(Long orderId);

    /**
     * 分期订单交付: 门店确认交付时触发用信放款,订单须处于已授信状态
     *
     * @param orderId 订单ID
     * @return 是否处理成功
     */
    Boolean deliver(Long orderId);

    /**
     * 应用 credit 回写或查单得到的同一用信结果。
     *
     * @param orderNo 商城订单号
     * @param loanRequestId 用信请求号
     * @param status 用信状态
     * @param billNo 借据编号，仅 SUCCESS 有效
     * @param message 结果说明
     */
    void applyLoanResult(String orderNo, String loanRequestId, String status, String billNo, String message);

    /** 应用 credit 经 Outbox 回写的首付状态；只推进首付事实，不直接推进放款或还款。 */
    void applyDownPaymentResult(RemoteInstallmentDownPaymentResultBo result);

    /** 应用 credit 回写的借据结清事实；只把还款中订单推进为已完成，幂等且不回退终态。 */
    void applyLoanSettled(RemoteInstallmentLoanSettledBo result);

    /** 按信贷侧借据状态对账还款中订单的结清事实；成功时同步修正传入订单对象。 */
    boolean reconcileSettlement(com.folypay.mall.domain.MallOrder order);

    /** 版本化授信合同生效后回填合同并推进待授信订单到已授信；不改写其他状态。 */
    boolean syncVersionedCreditApproval(com.folypay.mall.domain.MallOrder order,
                                        com.folypay.credit.api.domain.RemoteCreditGrantStateVo state);

    /** 首付回写滞后时按信贷侧支付事实对账并补齐商城订单首付状态。 */
    void reconcileDownPayment(com.folypay.mall.domain.MallOrder order);

    /**
     * 对账一笔放款处理中的订单。
     *
     * @param orderId 订单ID
     * @return 是否完成本次对账处理
     */
    Boolean reconcileLoan(Long orderId);

    /**
     * 分批对账放款处理中的订单。
     *
     * @param batchSize 批次大小
     * @return 本次成功处理的订单数
     */
    int reconcileLoans(int batchSize);

    /**
     * 分批恢复已取消订单的信贷关闭请求，使用原取消请求号幂等执行。
     *
     * @param batchSize 批次大小
     * @return 本次完成关闭的订单数
     */
    int reconcileCreditCancellations(int batchSize);

    /**
     * 后台取消订单,订单须处于待付款状态,取消后把占用的商品库存加回
     *
     * @param orderId      订单ID
     * @param cancelReason 取消原因
     * @return 是否处理成功
     */
    Boolean cancel(Long orderId, String cancelReason);

    /**
     * 客户取消本人的订单,不是本人的订单按不存在处理,取消后把占用的商品库存加回
     *
     * @param orderId 订单ID
     * @return 是否处理成功
     */
    Boolean cancelByCustomer(Long orderId);
}

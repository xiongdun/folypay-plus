package com.folypay.mall.domain.bo;

import com.folypay.mall.domain.MallOrder;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 订单业务对象 mall_order(后台查询与处理使用)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = MallOrder.class, reverseConvertGenerate = false)
public class MallOrderBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 订单ID
     */
    private Long orderId;

    /**
     * 订单编号
     */
    private String orderNo;

    /**
     * 下单客户账号ID
     */
    private Long userId;

    /**
     * 自提门店ID
     */
    private Long storeId;

    /**
     * 取货码
     */
    private String pickupCode;

    /**
     * 支付方式
     */
    private String payType;

    /**
     * 首付金额(分期)
     */
    private java.math.BigDecimal downPayment;

    /**
     * 分期金额(分期)
     */
    private java.math.BigDecimal installmentAmount;

    /**
     * 分期期数
     */
    private Integer installmentTerm;

    /**
     * 授信申请编号
     */
    private String creditApplyNo;

    /**
     * 授信合同编号
     */
    private String creditContractNo;

    /**
     * 借据编号
     */
    private String billNo;

    /**
     * 用信请求编号
     */
    private String loanRequestId;

    /**
     * 订单状态
     */
    private String status;

    /**
     * 取消原因(后台取消时填写)
     */
    private String cancelReason;

    /**
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();
}

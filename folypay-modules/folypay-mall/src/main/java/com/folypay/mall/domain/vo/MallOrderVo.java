package com.folypay.mall.domain.vo;

import com.folypay.mall.domain.MallOrder;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单视图对象 mall_order
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = MallOrder.class)
public class MallOrderVo implements Serializable {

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
     * 取货码
     */
    private String pickupCode;

    /**
     * 下单客户账号ID
     */
    private Long userId;

    /**
     * 自提门店ID
     */
    private Long storeId;

    /**
     * 下单时西班牙语门店名
     */
    private String storeNameEs;

    /**
     * 下单时中文门店名
     */
    private String storeNameZh;

    /**
     * 下单时英文门店名
     */
    private String storeNameEn;

    /**
     * 联系人姓名
     */
    private String contactName;

    /**
     * 联系电话
     */
    private String contactPhone;

    /**
     * 应付总金额(含增值税)
     */
    private BigDecimal totalAmount;

    /**
     * 增值税率(百分比)
     */
    private BigDecimal ivaRate;

    /**
     * 增值税额
     */
    private BigDecimal ivaAmount;

    /**
     * 税前金额
     */
    private BigDecimal subtotalAmount;

    /**
     * 币种
     */
    private String currency;

    /**
     * 是否需要发票(0否 1是)
     */
    private String invoiceRequired;

    /**
     * 发票购方税号
     */
    private String invoiceRfc;

    /**
     * 发票购方名称
     */
    private String invoiceName;

    /**
     * 发票购方税务身份
     */
    private String invoiceTaxRegime;

    /**
     * 发票购方税务地址邮编
     */
    private String invoicePostalCode;

    /**
     * 支付方式
     */
    private String payType;

    /**
     * 订单来源
     */
    private String source;

    /**
     * 首付金额(分期)
     */
    private BigDecimal downPayment;

    /**
     * 分期金额(分期)
     */
    private BigDecimal installmentAmount;

    /**
     * 分期期数
     */
    private Integer installmentTerm;

    /** 首付状态，与交付状态分离。 */
    private String downPaymentStatus;
    private String downPaymentPaymentNo;
    private String downPaymentChannel;
    private LocalDateTime downPaymentPaidTime;
    private BigDecimal downPaymentReceiptAmount;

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
     * 全款订单客户展示阶段：PENDING_PAYMENT/PAYMENT_CONFIRM/DELIVERY/COMPLETED；非全款或已取消为空
     */
    private String fullPayStage;

    /**
     * 完成时间
     */
    private LocalDateTime finishTime;

    /**
     * 门店交付确认时间
     */
    private LocalDateTime deliverTime;

    /**
     * 最终放款成功/还款开始时间
     */
    private LocalDateTime repayStartTime;

    /**
     * 最近用信结果或失败原因
     */
    private String loanResultMessage;

    /**
     * 取消时间
     */
    private LocalDateTime cancelTime;

    /**
     * 取消方
     */
    private String cancelBy;

    /**
     * 取消原因
     */
    private String cancelReason;

    /**
     * 信贷取消请求编号
     */
    private String creditCancelRequestId;

    /**
     * 信贷取消处理状态
     */
    private String creditCancelStatus;

    /**
     * 客户下单留言
     */
    private String userRemark;

    /**
     * 订单明细
     */
    private List<MallOrderItemVo> items;

    /**
     * 客户下单时间
     */
    private LocalDateTime createTime;
}

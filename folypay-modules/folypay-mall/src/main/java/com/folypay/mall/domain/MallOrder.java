package com.folypay.mall.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单表 mall_order
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mall_order")
public class MallOrder extends BaseEntity {

    /**
     * 订单ID
     */
    @TableId(value = "order_id")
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
     * 首付金额(分期,含增值税)
     */
    private BigDecimal downPayment;

    /**
     * 分期金额(商品价格减首付,含增值税)
     */
    private BigDecimal installmentAmount;

    /**
     * 分期期数
     */
    private Integer installmentTerm;

    /**
     * 首付状态(NOT_STARTED/WAIT_PAY/PROCESSING/UNKNOWN/RECOVERING/SUCCESS/FAILED/EXPIRED)
     */
    private String downPaymentStatus;

    /**
     * 最近首付支付单号
     */
    private String downPaymentPaymentNo;

    /**
     * 首付渠道
     */
    private String downPaymentChannel;

    /**
     * 首付渠道最终成功时间
     */
    private LocalDateTime downPaymentPaidTime;

    /**
     * 首付渠道实收金额
     */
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
     * 用信请求编号(交付重试保持不变)
     */
    private String loanRequestId;

    /**
     * 订单状态
     */
    private String status;

    /**
     * 完成时间
     */
    private LocalDateTime finishTime;

    /**
     * 门店交付确认时间
     */
    private LocalDateTime deliverTime;

    /**
     * 线上线下销售流程ID(旧订单为空,不代表业务归属变更)
     */
    private Long purchaseProcessId;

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
     * 取消方(CUSTOMER客户 ADMIN后台)
     */
    private String cancelBy;

    /**
     * 取消原因
     */
    private String cancelReason;

    /**
     * 信贷取消请求编号(取消重试保持不变)
     */
    private String creditCancelRequestId;

    /**
     * 信贷取消处理状态(PENDING/SUCCESS/REJECTED)
     */
    private String creditCancelStatus;

    /**
     * 客户下单留言
     */
    private String userRemark;

    /**
     * 订单来源(CUSTOMER/STORE_PC/FOAL)
     */
    private String source;

    /**
     * 代客下单员工ID
     */
    private Long employeeId;

    /**
     * 门店稳定下单请求号
     */
    private String storeRequestId;

    /**
     * 订单约定车辆VIN
     */
    private String vehicleVin;

    /**
     * 代客订单认领状态(UNCLAIMED/CLAIMED)
     */
    private String claimStatus;

    /**
     * 规范化手机号SHA-256
     */
    private String contactPhoneHash;

    /**
     * 手机号区号
     */
    private String contactPhoneRegion;

    /**
     * 全款收款来源(OFFLINE/ONLINE)
     */
    private String collectionSource;

    /**
     * 删除标志(0存在 1删除)
     */
    @TableLogic
    private String delFlag;
}

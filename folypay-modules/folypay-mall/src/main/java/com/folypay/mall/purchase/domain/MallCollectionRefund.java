package com.folypay.mall.purchase.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 全款退款或冲正事实,必须关联原成功收款。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mall_collection_refund")
public class MallCollectionRefund extends BaseEntity {

    /** 退款ID */
    @TableId(value = "refund_id")
    private Long refundId;
    /** 退款单号 */
    private String refundNo;
    /** 原成功收款ID */
    private Long collectionId;
    /** 订单ID */
    private Long orderId;
    /** 退款金额 */
    private BigDecimal amount;
    /** 币种 */
    private String currency;
    /** 原收款来源 */
    private String sourceType;
    /** 退款渠道 */
    private String channel;
    /** 退款状态 */
    private String status;
    /** 来源内稳定请求号 */
    private String requestId;
    /** 退款凭证或受控引用 */
    private String evidenceRef;
    /** 退款登记员工ID */
    private Long registeredByEmployeeId;
    /** 退款登记时间 */
    private LocalDateTime registeredAt;
    /** 客户退款确认账号ID */
    private Long confirmedByCustomerId;
    /** 客户退款确认时间 */
    private LocalDateTime confirmedAt;
    /** 渠道退款流水 */
    private String channelRefundNo;
    /** 最终退款成功时间 */
    private LocalDateTime paidAt;
    /** 失败摘要 */
    private String failureMessage;
    /** 乐观锁版本 */
    @Version
    private Integer version;
    /** 删除标志 */
    @TableLogic
    private String delFlag;
}

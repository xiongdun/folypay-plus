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
 * 商城全款收款尝试,独立于信贷首付与还款支付。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mall_collection_order")
public class MallCollectionOrder extends BaseEntity {

    /** 收款尝试ID */
    @TableId(value = "collection_id")
    private Long collectionId;
    /** 收款单号 */
    private String collectionNo;
    /** 商城订单ID */
    private Long orderId;
    /** 商城订单编号 */
    private String orderNo;
    /** 销售流程ID */
    private Long purchaseProcessId;
    /** 订单客户账号ID */
    private Long customerUserId;
    /** 订单门店ID */
    private Long storeId;
    /** OFFLINE/ONLINE */
    private String sourceType;
    /** 收款或支付渠道 */
    private String channel;
    /** 应付全款金额 */
    private BigDecimal amount;
    /** 币种 */
    private String currency;
    /** 收款尝试状态 */
    private String status;
    /** 待确认收款尝试的过期时间 */
    private LocalDateTime expiresAt;
    /** 来源内稳定请求号 */
    private String requestId;
    /** 线上渠道适配器 */
    private String provider;
    /** 渠道流水 */
    private String channelTradeNo;
    /** 线下凭证或受控引用 */
    private String evidenceRef;
    /** 线下登记员工ID */
    private Long registeredByEmployeeId;
    /** 线下登记时间 */
    private LocalDateTime registeredAt;
    /** 客户确认账号ID */
    private Long confirmedByCustomerId;
    /** 客户确认时间 */
    private LocalDateTime confirmedAt;
    /** 客户拒绝时间 */
    private LocalDateTime rejectedAt;
    /** 客户拒绝或争议说明 */
    private String rejectReason;
    /** 失败或未知编码 */
    private String failureCode;
    /** 脱敏失败摘要 */
    private String failureMessage;
    /** 最终成功时间 */
    private LocalDateTime paidAt;
    /** 成功占位=order_id,数据库唯一约束保证单订单单成功 */
    private Long successLock;
    /** 乐观锁版本 */
    @Version
    private Integer version;
    /** 删除标志 */
    @TableLogic
    private String delFlag;
}

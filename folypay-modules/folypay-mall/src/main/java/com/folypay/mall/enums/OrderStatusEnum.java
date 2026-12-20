package com.folypay.mall.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 订单状态
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Getter
@AllArgsConstructor
public enum OrderStatusEnum {

    /** 待付款 */
    UNPAID("UNPAID", "待付款"),
    /** 已完成 */
    COMPLETED("COMPLETED", "已完成"),
    /** 已取消 */
    CANCELLED("CANCELLED", "已取消"),
    /** 待授信(分期) */
    PENDING_CREDIT("PENDING_CREDIT", "待授信"),
    /** 已授信/待交付(分期) */
    CREDIT_APPROVED("CREDIT_APPROVED", "已授信/待交付"),
    /** 放款处理中(分期) */
    DISBURSING("DISBURSING", "放款处理中"),
    /** 用信已拒绝(分期,已交付不回补库存) */
    LOAN_REJECTED("LOAN_REJECTED", "用信已拒绝"),
    /** 还款中(分期) */
    REPAYING("REPAYING", "还款中"),
    /** 已拒绝(分期) */
    CREDIT_REJECTED("CREDIT_REJECTED", "已拒绝");

    /** 状态编码(与字典值一致) */
    private final String code;
    /** 中文描述 */
    private final String label;
}

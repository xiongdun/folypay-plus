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
    CANCELLED("CANCELLED", "已取消");

    /** 状态编码(与字典值一致) */
    private final String code;
    /** 中文描述 */
    private final String label;
}

package com.folypay.mall.purchase.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.List;

/** 全款收款尝试状态。终态事实不可因迟到结果回退。 */
@Getter
@AllArgsConstructor
public enum CollectionStatusEnum {
    WAIT_CONFIRM("WAIT_CONFIRM", "待客户确认"),
    CREATED("CREATED", "已创建"),
    WAIT_PAY("WAIT_PAY", "待支付"),
    PROCESSING("PROCESSING", "处理中"),
    UNKNOWN("UNKNOWN", "结果未知"),
    RECOVERING("RECOVERING", "恢复查询中"),
    SUCCESS("SUCCESS", "收款成功"),
    FAILED("FAILED", "收款失败"),
    EXPIRED("EXPIRED", "已过期"),
    VOID("VOID", "已作废");

    private final String code;
    private final String label;

    public static boolean open(String status) {
        return !List.of(SUCCESS.code, FAILED.code, EXPIRED.code, VOID.code).contains(status);
    }
}

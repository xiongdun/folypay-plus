package com.folypay.credit.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** 支付交易过程状态；终态不代表本地账务一定已完成。 */
@Getter
@AllArgsConstructor
public enum PaymentStatusEnum {
    CREATED("CREATED", "已创建"),
    WAIT_PAY("WAIT_PAY", "等待客户支付"),
    PROCESSING("PROCESSING", "渠道处理中"),
    UNKNOWN("UNKNOWN", "结果未知"),
    RECOVERING("RECOVERING", "查单恢复中"),
    SUCCESS("SUCCESS", "渠道最终成功"),
    FAILED("FAILED", "渠道最终失败"),
    EXPIRED("EXPIRED", "支付指令过期");

    private final String code;
    private final String label;

    public boolean terminal() {
        return this == SUCCESS || this == FAILED || this == EXPIRED;
    }
}

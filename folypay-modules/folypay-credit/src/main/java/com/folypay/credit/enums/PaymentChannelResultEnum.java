package com.folypay.credit.enums;

/** 渠道最终结论；非终态统一为 NONE，不能用处理中冒充成功或失败。 */
public enum PaymentChannelResultEnum {
    NONE,
    SUCCESS,
    FAILED,
    EXPIRED
}

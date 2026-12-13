package com.folypay.credit.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 授信合同状态
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Getter
@AllArgsConstructor
public enum CreditContractStatusEnum {

    /** 生效 */
    EFFECTIVE("EFFECTIVE", "生效"),
    /** 到期 */
    EXPIRED("EXPIRED", "到期"),
    /** 终止 */
    TERMINATED("TERMINATED", "终止"),
    /** 失效 */
    INVALID("INVALID", "失效");

    /** 状态编码(与字典值一致) */
    private final String code;
    /** 中文描述 */
    private final String label;
}

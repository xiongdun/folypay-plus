package com.folypay.credit.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 信贷产品类型
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Getter
@AllArgsConstructor
public enum ProductTypeEnum {

    /** 现金消费贷 */
    CASH("CASH", "现金消费贷"),
    /** 消费分期 */
    INSTALLMENT("INSTALLMENT", "消费分期"),
    /** 个人经营贷 */
    BUSINESS("BUSINESS", "个人经营贷");

    /** 状态编码(与字典值一致) */
    private final String code;
    /** 中文描述 */
    private final String label;
}

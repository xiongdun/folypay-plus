package com.folypay.mall.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 客户分期草稿分步
 *
 * @author xiongdun
 * @since 2026/12/19
 */
@Getter
@AllArgsConstructor
public enum InstallmentDraftSectionEnum {
    PERSONAL("个人与证件"),
    ADDRESS("地址"),
    EMPLOYMENT("工作"),
    CONTACTS("联系人"),
    BANK("银行账户"),
    DOCUMENTS("影像引用"),
    CONSENTS("授权");

    private final String label;
}

package com.folypay.credit.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 额度变动类型
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Getter
@AllArgsConstructor
public enum CreditLineChangeTypeEnum {

    /** 占用 */
    OCCUPY("OCCUPY", "占用"),
    /** 释放 */
    RELEASE("RELEASE", "释放"),
    /** 调整 */
    ADJUST("ADJUST", "调整"),
    /** 冻结 */
    FREEZE("FREEZE", "冻结"),
    /** 解冻 */
    UNFREEZE("UNFREEZE", "解冻"),
    /** 到期 */
    EXPIRE("EXPIRE", "到期");

    /** 状态编码(与字典值一致) */
    private final String code;
    /** 中文描述 */
    private final String label;
}

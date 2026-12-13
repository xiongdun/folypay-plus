package com.folypay.mall.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 商城通用启停状态
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Getter
@AllArgsConstructor
public enum EnableStatusEnum {

    /** 启用 */
    ENABLE("ENABLE", "启用"),
    /** 停用 */
    DISABLE("DISABLE", "停用");

    /** 状态编码(与字典值一致) */
    private final String code;
    /** 中文描述 */
    private final String label;
}

package com.folypay.credit.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 信贷产品状态
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Getter
@AllArgsConstructor
public enum ProductStatusEnum {

    /** 草稿 */
    DRAFT("DRAFT", "草稿"),
    /** 上架 */
    ON_SHELF("ON_SHELF", "上架"),
    /** 下架 */
    OFF_SHELF("OFF_SHELF", "下架"),
    /** 归档 */
    ARCHIVED("ARCHIVED", "归档");

    /** 状态编码(与字典值一致) */
    private final String code;
    /** 中文描述 */
    private final String label;
}

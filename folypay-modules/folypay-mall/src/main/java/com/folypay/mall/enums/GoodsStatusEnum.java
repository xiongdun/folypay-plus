package com.folypay.mall.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 商品上架状态
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Getter
@AllArgsConstructor
public enum GoodsStatusEnum {

    /** 上架 */
    ON_SHELF("ON_SHELF", "上架"),
    /** 下架 */
    OFF_SHELF("OFF_SHELF", "下架");

    /** 状态编码(与字典值一致) */
    private final String code;
    /** 中文描述 */
    private final String label;
}

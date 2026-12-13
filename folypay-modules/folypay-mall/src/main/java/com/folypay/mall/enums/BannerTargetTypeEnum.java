package com.folypay.mall.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 轮播图点击动作
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Getter
@AllArgsConstructor
public enum BannerTargetTypeEnum {

    /** 无动作 */
    NONE("NONE", "无"),
    /** 商品详情 */
    GOODS("GOODS", "商品详情"),
    /** 促销活动 */
    PROMOTION("PROMOTION", "促销活动"),
    /** 外部地址 */
    URL("URL", "外部地址");

    /** 动作编码(与字典值一致) */
    private final String code;
    /** 中文描述 */
    private final String label;
}

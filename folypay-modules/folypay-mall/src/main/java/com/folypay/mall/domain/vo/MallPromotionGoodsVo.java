package com.folypay.mall.domain.vo;

import com.folypay.mall.domain.MallPromotionGoods;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 促销活动商品关联视图对象 mall_promotion_goods
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = MallPromotionGoods.class)
public class MallPromotionGoodsVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    private Long promotionGoodsId;

    /**
     * 促销活动ID
     */
    private Long promotionId;

    /**
     * 商品ID
     */
    private Long goodsId;
}

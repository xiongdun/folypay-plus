package com.folypay.mall.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 促销活动商品关联表 mall_promotion_goods(纯关系表,删除即物理删除)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mall_promotion_goods")
public class MallPromotionGoods extends BaseEntity {

    /**
     * 主键
     */
    @TableId(value = "promotion_goods_id")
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

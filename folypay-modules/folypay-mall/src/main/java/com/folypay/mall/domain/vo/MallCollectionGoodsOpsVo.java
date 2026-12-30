package com.folypay.mall.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/** 商城收款详情关联的订单商品快照。 */
@Data
public class MallCollectionGoodsOpsVo implements Serializable {

    private Long goodsId;
    private String goodsNameZh;
    private String goodsNameEs;
    private String goodsNameEn;
    private Integer quantity;
    private BigDecimal price;
    private BigDecimal subtotalAmount;
}

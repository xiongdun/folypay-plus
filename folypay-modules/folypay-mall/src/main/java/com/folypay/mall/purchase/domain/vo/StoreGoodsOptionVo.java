package com.folypay.mall.purchase.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/** 门店工作台可售商品选项。 */
@Data
public class StoreGoodsOptionVo implements Serializable {
    private Long goodsId;
    private String goodsCode;
    private String brand;
    private String nameEs;
    private String nameZh;
    private String nameEn;
    private BigDecimal price;
    private Integer stockQuantity;
}

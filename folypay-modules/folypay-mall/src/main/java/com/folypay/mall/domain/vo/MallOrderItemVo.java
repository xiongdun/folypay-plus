package com.folypay.mall.domain.vo;

import com.folypay.common.translation.annotation.Translation;
import com.folypay.common.translation.constant.TransConstant;
import com.folypay.mall.domain.MallOrderItem;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 订单明细视图对象 mall_order_item
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = MallOrderItem.class)
public class MallOrderItemVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 订单明细ID
     */
    private Long orderItemId;

    /**
     * 订单ID
     */
    private Long orderId;

    /**
     * 商品ID
     */
    private Long goodsId;

    /**
     * 下单时西班牙语商品名
     */
    private String goodsNameEs;

    /**
     * 下单时中文商品名
     */
    private String goodsNameZh;

    /**
     * 下单时英文商品名
     */
    private String goodsNameEn;

    /**
     * 下单时商品封面图OSS文件编号
     */
    private Long imageOssId;

    /**
     * 商品封面图地址
     */
    @Translation(type = TransConstant.OSS_ID_TO_URL, mapper = "imageOssId")
    private String imageUrl;

    /**
     * 下单时单价(含增值税)
     */
    private BigDecimal price;

    /**
     * 购买数量
     */
    private Integer quantity;

    /**
     * 小计金额(含增值税)
     */
    private BigDecimal subtotalAmount;
}

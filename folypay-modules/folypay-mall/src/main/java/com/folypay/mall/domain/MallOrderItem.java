package com.folypay.mall.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 订单明细表 mall_order_item
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mall_order_item")
public class MallOrderItem extends BaseEntity {

    /**
     * 订单明细ID
     */
    @TableId(value = "order_item_id")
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

    /**
     * 删除标志(0存在 1删除)
     */
    @TableLogic
    private String delFlag;
}

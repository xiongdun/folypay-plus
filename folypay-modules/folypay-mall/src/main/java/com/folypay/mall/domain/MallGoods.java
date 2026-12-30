package com.folypay.mall.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 商品表 mall_goods
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mall_goods")
public class MallGoods extends BaseEntity {

    /**
     * 商品ID
     */
    @TableId(value = "goods_id")
    private Long goodsId;

    /**
     * 所属分类ID
     */
    private Long categoryId;

    /**
     * 商品编码
     */
    private String goodsCode;

    /**
     * 品牌
     */
    private String brand;

    /**
     * 型号
     */
    private String model;

    /**
     * 最低首付金额(含税)
     */
    private BigDecimal minDownPayment;

    /**
     * 西班牙语商品名
     */
    private String nameEs;

    /**
     * 中文商品名
     */
    private String nameZh;

    /**
     * 英文商品名
     */
    private String nameEn;

    /**
     * 西班牙语商品描述
     */
    private String descriptionEs;

    /**
     * 中文商品描述
     */
    private String descriptionZh;

    /**
     * 英文商品描述
     */
    private String descriptionEn;

    /**
     * 售价(含增值税)
     */
    private BigDecimal price;

    /**
     * 划线价(仅用于展示折扣)
     */
    private BigDecimal originalPrice;

    /**
     * 币种
     */
    private String currency;

    /**
     * 库存数量
     */
    private Integer stockQuantity;

    /**
     * 保修月数
     */
    private Integer warrantyMonths;

    /**
     * 封面图OSS文件编号
     */
    private Long coverOssId;

    /**
     * 详情图OSS文件编号(逗号分隔)
     */
    private String imageOssIds;

    /**
     * 上架状态
     */
    private String status;

    /**
     * 是否热门商品(0否 1是)
     */
    private String isHot;

    /**
     * 显示顺序
     */
    private Integer sortOrder;

    /**
     * 删除标志(0存在 1删除)
     */
    @TableLogic
    private String delFlag;
}

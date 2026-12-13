package com.folypay.mall.domain.vo;

import com.folypay.common.translation.annotation.Translation;
import com.folypay.common.translation.constant.TransConstant;
import com.folypay.mall.domain.MallGoods;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商品视图对象 mall_goods
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = MallGoods.class)
public class MallGoodsVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 商品ID
     */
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
     * 划线价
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
     * 封面图地址
     */
    @Translation(type = TransConstant.OSS_ID_TO_URL, mapper = "coverOssId")
    private String coverUrl;

    /**
     * 详情图OSS文件编号(逗号分隔)
     */
    private String imageOssIds;

    /**
     * 详情图地址(逗号分隔)
     */
    @Translation(type = TransConstant.OSS_ID_TO_URL, mapper = "imageOssIds")
    private String imageUrls;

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
     * 备注
     */
    private String remark;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;
}

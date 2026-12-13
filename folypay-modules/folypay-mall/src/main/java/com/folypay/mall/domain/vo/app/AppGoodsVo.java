package com.folypay.mall.domain.vo.app;

import com.folypay.common.translation.annotation.Translation;
import com.folypay.common.translation.constant.TransConstant;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 对客商品视图对象(名称与描述已按客户语言解析)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
public class AppGoodsVo implements Serializable {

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
     * 所属分类名称(客户语言)
     */
    private String categoryName;

    /**
     * 商品名称(客户语言,缺失时为西班牙语)
     */
    private String name;

    /**
     * 商品描述(客户语言,缺失时为西班牙语)
     */
    private String description;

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
     * 是否有货
     */
    private Boolean inStock;

    /**
     * 品牌
     */
    private String brand;

    /**
     * 型号
     */
    private String model;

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
     * 详情图地址(逗号分隔,与文件编号顺序一致)
     */
    @Translation(type = TransConstant.OSS_ID_TO_URL, mapper = "imageOssIds")
    private String imageUrls;
}

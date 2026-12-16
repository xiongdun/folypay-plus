package com.folypay.mall.domain.bo;

import com.folypay.common.core.validate.AddGroup;
import com.folypay.common.core.validate.EditGroup;
import com.folypay.mall.domain.MallGoods;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/**
 * 商品业务对象 mall_goods
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = MallGoods.class, reverseConvertGenerate = false)
public class MallGoodsBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 商品ID
     */
    @NotNull(message = "商品ID不能为空", groups = EditGroup.class)
    private Long goodsId;

    /**
     * 所属分类ID
     */
    @NotNull(message = "所属分类不能为空", groups = {AddGroup.class, EditGroup.class})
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
    @NotBlank(message = "西班牙语商品名不能为空", groups = {AddGroup.class, EditGroup.class})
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
    @NotNull(message = "售价不能为空", groups = {AddGroup.class, EditGroup.class})
    @DecimalMin(value = "0", message = "售价不能为负数", groups = {AddGroup.class, EditGroup.class})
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
    @NotNull(message = "库存数量不能为空", groups = {AddGroup.class, EditGroup.class})
    @Min(value = 0, message = "库存数量不能为负数", groups = {AddGroup.class, EditGroup.class})
    private Integer stockQuantity;

    /**
     * 保修月数
     */
    private Integer warrantyMonths;

    /**
     * 封面图OSS文件编号
     */
    @NotNull(message = "商品封面图不能为空", groups = {AddGroup.class, EditGroup.class})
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
     * 备注
     */
    private String remark;

    /**
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();
}

package com.folypay.mall.domain.bo;

import com.folypay.common.core.validate.AddGroup;
import com.folypay.common.core.validate.EditGroup;
import com.folypay.mall.domain.MallCategory;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 商品分类业务对象 mall_category
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = MallCategory.class, reverseConvertGenerate = false)
public class MallCategoryBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 分类ID
     */
    @NotNull(message = "分类ID不能为空", groups = EditGroup.class)
    private Long categoryId;

    /**
     * 上级分类ID(0为一级分类,最多两级)
     */
    private Long parentId;

    /**
     * 西班牙语分类名
     */
    @NotBlank(message = "西班牙语分类名不能为空", groups = {AddGroup.class, EditGroup.class})
    private String nameEs;

    /**
     * 中文分类名
     */
    private String nameZh;

    /**
     * 英文分类名
     */
    private String nameEn;

    /**
     * 分类图标OSS文件编号
     */
    private Long iconOssId;

    /**
     * 显示顺序
     */
    private Integer sortOrder;

    /**
     * 状态(ENABLE启用 DISABLE停用)
     */
    private String status;

    /**
     * 备注
     */
    private String remark;

    /**
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();
}

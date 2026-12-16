package com.folypay.mall.domain.vo;

import com.folypay.common.translation.annotation.Translation;
import com.folypay.common.translation.constant.TransConstant;
import com.folypay.mall.domain.MallCategory;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 商品分类视图对象 mall_category
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = MallCategory.class)
public class MallCategoryVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 分类ID
     */
    private Long categoryId;

    /**
     * 上级分类ID(0为一级分类)
     */
    private Long parentId;

    /**
     * 西班牙语分类名
     */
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
     * 分类图标地址
     */
    @Translation(type = TransConstant.OSS_ID_TO_URL, mapper = "iconOssId")
    private String iconUrl;

    /**
     * 显示顺序
     */
    private Integer sortOrder;

    /**
     * 状态
     */
    private String status;

    /**
     * 备注
     */
    private String remark;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;
}

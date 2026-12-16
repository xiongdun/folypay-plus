package com.folypay.mall.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 商品分类表 mall_category
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mall_category")
public class MallCategory extends BaseEntity {

    /**
     * 分类ID
     */
    @TableId(value = "category_id")
    private Long categoryId;

    /**
     * 上级分类ID(0为一级分类,最多两级)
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
     * 显示顺序
     */
    private Integer sortOrder;

    /**
     * 状态(ENABLE启用 DISABLE停用)
     */
    private String status;

    /**
     * 删除标志(0存在 1删除)
     */
    @TableLogic
    private String delFlag;
}

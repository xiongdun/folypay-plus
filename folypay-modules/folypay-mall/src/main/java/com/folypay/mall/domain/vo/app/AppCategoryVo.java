package com.folypay.mall.domain.vo.app;

import com.folypay.common.translation.annotation.Translation;
import com.folypay.common.translation.constant.TransConstant;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 对客分类视图对象(名称已按客户语言解析)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
public class AppCategoryVo implements Serializable {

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
     * 分类名称(客户语言,缺失时为西班牙语)
     */
    private String name;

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
}

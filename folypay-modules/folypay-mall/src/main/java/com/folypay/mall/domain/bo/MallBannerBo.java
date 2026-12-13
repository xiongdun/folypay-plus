package com.folypay.mall.domain.bo;

import com.folypay.common.core.validate.AddGroup;
import com.folypay.common.core.validate.EditGroup;
import com.folypay.mall.domain.MallBanner;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 轮播图业务对象 mall_banner
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = MallBanner.class, reverseConvertGenerate = false)
public class MallBannerBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 轮播图ID
     */
    @NotNull(message = "轮播图ID不能为空", groups = EditGroup.class)
    private Long bannerId;

    /**
     * 西班牙语标题
     */
    private String titleEs;

    /**
     * 中文标题
     */
    private String titleZh;

    /**
     * 英文标题
     */
    private String titleEn;

    /**
     * 图片OSS文件编号
     */
    @NotNull(message = "轮播图图片不能为空", groups = {AddGroup.class, EditGroup.class})
    private Long imageOssId;

    /**
     * 点击动作(NONE无 GOODS商品详情 PROMOTION促销活动 URL外部地址)
     */
    private String targetType;

    /**
     * 点击目标值
     */
    private String targetValue;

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

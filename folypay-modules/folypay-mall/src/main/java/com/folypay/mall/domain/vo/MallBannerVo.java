package com.folypay.mall.domain.vo;

import com.folypay.common.translation.annotation.Translation;
import com.folypay.common.translation.constant.TransConstant;
import com.folypay.mall.domain.MallBanner;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 轮播图视图对象 mall_banner
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = MallBanner.class)
public class MallBannerVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 轮播图ID
     */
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
    private Long imageOssId;

    /**
     * 图片地址
     */
    @Translation(type = TransConstant.OSS_ID_TO_URL, mapper = "imageOssId")
    private String imageUrl;

    /**
     * 点击动作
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

package com.folypay.mall.domain.vo;

import com.folypay.common.translation.annotation.Translation;
import com.folypay.common.translation.constant.TransConstant;
import com.folypay.mall.domain.MallPromotion;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 促销活动视图对象 mall_promotion
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = MallPromotion.class)
public class MallPromotionVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 促销活动ID
     */
    private Long promotionId;

    /**
     * 西班牙语活动标题
     */
    private String titleEs;

    /**
     * 中文活动标题
     */
    private String titleZh;

    /**
     * 英文活动标题
     */
    private String titleEn;

    /**
     * 西班牙语活动描述
     */
    private String descriptionEs;

    /**
     * 中文活动描述
     */
    private String descriptionZh;

    /**
     * 英文活动描述
     */
    private String descriptionEn;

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
     * 活动开始时间
     */
    private LocalDateTime startTime;

    /**
     * 活动结束时间
     */
    private LocalDateTime endTime;

    /**
     * 显示顺序
     */
    private Integer sortOrder;

    /**
     * 状态
     */
    private String status;

    /**
     * 关联的商品ID列表
     */
    private List<Long> goodsIds;

    /**
     * 备注
     */
    private String remark;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;
}

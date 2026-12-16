package com.folypay.mall.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 促销活动表 mall_promotion
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mall_promotion")
public class MallPromotion extends BaseEntity {

    /**
     * 促销活动ID
     */
    @TableId(value = "promotion_id")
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
     * 活动开始时间(墨西哥城时间)
     */
    private LocalDateTime startTime;

    /**
     * 活动结束时间(墨西哥城时间)
     */
    private LocalDateTime endTime;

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

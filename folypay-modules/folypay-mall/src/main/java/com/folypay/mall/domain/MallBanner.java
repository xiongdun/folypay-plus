package com.folypay.mall.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 轮播图表 mall_banner
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mall_banner")
public class MallBanner extends BaseEntity {

    /**
     * 轮播图ID
     */
    @TableId(value = "banner_id")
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
     * 删除标志(0存在 1删除)
     */
    @TableLogic
    private String delFlag;
}

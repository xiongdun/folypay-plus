package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 名单特征宽表与版本化评分 risk_list_feature_wide。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_list_feature_wide")
public class RiskListFeatureWide extends BaseEntity {

    @TableId(value = "feature_id")
    private Long featureId;

    private String subjectType;

    private String subjectHash;

    private LocalDateTime snapshotTime;

    private Long institutionId;

    private Long productId;

    private String scoringVersion;

    private Integer tier1HitCount;

    private Integer tier2HitCount;

    private Integer tier3HitCount;

    private Integer recentHitDays;

    private String maxSeverity;

    private BigDecimal institutionCredibility;

    private BigDecimal productSimilarity;

    private BigDecimal rawScore;

    /** 名单等级(A-E) */
    private String listLevel;

    private String detailJson;

    private String remark;

    @TableLogic
    private String delFlag;
}

package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 名单样本标签成熟度表 risk_list_label_sample。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_list_label_sample")
public class RiskListLabelSample extends BaseEntity {

    @TableId(value = "label_sample_id")
    private Long labelSampleId;

    private Long hitFactId;

    private String subjectType;

    private String subjectHash;

    private Long institutionId;

    private Long productId;

    /** 样本口径(SHORT_LOAN/INSTALLMENT) */
    private String sampleType;

    /** 标签状态(IMMATURE/MATURE/GREY/INVALID) */
    private String labelStatus;

    /** 好坏标记(GOOD/BAD/GREY) */
    private String goodBadFlag;

    private Integer overdueDays;

    private Integer maxOverdueDays;

    private LocalDateTime observationTime;

    private LocalDateTime performanceStartTime;

    private LocalDateTime performanceEndTime;

    private LocalDateTime maturedTime;

    /** 时点校验状态(NOT_CHECKED/PASSED/FAILED) */
    private String pointInTimeStatus;

    private String sourceEventId;

    private String remark;

    @TableLogic
    private String delFlag;
}

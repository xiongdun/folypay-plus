package com.folypay.risk.domain.vo;

import com.folypay.risk.domain.RiskSampleLabel;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 风险样本标签视图对象。 */
@Data
@AutoMapper(target = RiskSampleLabel.class)
public class RiskSampleLabelVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    /** 标签ID */ private Long labelId;
    /** 样本ID */ private Long sampleId;
    /** Y定义ID */ private Long yDefId;
    /** Y编码 */ private String yCode;
    /** Y版本 */ private String yVersion;
    /** 标签版本 */ private Integer labelVersion;
    /** 标签类型 */ private String labelType;
    /** 原始值 */ private String labelValue;
    /** 数值标签 */ private BigDecimal numericValue;
    /** 标签状态 */ private String labelStatus;
    /** 观察点 */ private LocalDateTime observationTime;
    /** 表现期开始 */ private LocalDateTime performanceStartTime;
    /** 表现期结束 */ private LocalDateTime performanceEndTime;
    /** 成熟时间 */ private LocalDateTime matureTime;
    /** 最近成熟校验时间 */ private LocalDateTime maturityCheckTime;
    /** 失效原因 */ private String invalidateReason;
    /** 来源事件ID */ private String sourceEventId;
    /** 拒绝推断标志 */ private String rejectInferenceFlag;
    /** 备注 */ private String remark;
    /** 创建者 */ private Long createBy;
    /** 创建时间 */ private LocalDateTime createTime;
    /** 更新者 */ private Long updateBy;
    /** 更新时间 */ private LocalDateTime updateTime;
}

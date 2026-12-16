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
 * 风险样本版本化标签 risk_sample_label。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_sample_label")
public class RiskSampleLabel extends BaseEntity {

    /** 样本标签ID */
    @TableId(value = "label_id")
    private Long labelId;
    /** 样本ID */
    private Long sampleId;
    /** Y定义版本ID */
    private Long yDefId;
    /** Y定义编码 */
    private String yCode;
    /** Y定义版本 */
    private String yVersion;
    /** 标签版本(修正追加新版本) */
    private Integer labelVersion;
    /** 标签类型 */
    private String labelType;
    /** 标签原始值 */
    private String labelValue;
    /** 数值标签或违约概率 */
    private BigDecimal numericValue;
    /** 标签状态 */
    private String labelStatus;
    /** 观察点 */
    private LocalDateTime observationTime;
    /** 表现期开始时间 */
    private LocalDateTime performanceStartTime;
    /** 表现期结束时间 */
    private LocalDateTime performanceEndTime;
    /** 实际成熟时间 */
    private LocalDateTime matureTime;
    /** 最近成熟校验时间 */
    private LocalDateTime maturityCheckTime;
    /** 标签失效原因 */
    private String invalidateReason;
    /** 标签来源事件编号 */
    private String sourceEventId;
    /** 拒绝推断标签标志 */
    private String rejectInferenceFlag;
    /** 备注 */
    private String remark;
    /** 删除标志(0存在 1删除) */
    @TableLogic
    private String delFlag;
}

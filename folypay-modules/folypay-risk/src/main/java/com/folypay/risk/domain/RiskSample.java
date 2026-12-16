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
 * 风险样本及观察期、表现期 risk_sample。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_sample")
public class RiskSample extends BaseEntity {

    /** 样本ID */
    @TableId(value = "sample_id")
    private Long sampleId;
    /** 样本编号 */
    private String sampleNo;
    /** 来源决策ID */
    private Long decisionId;
    /** 来源风险事件编号 */
    private String sourceEventId;
    /** 来源风险处置ID */
    private Long actionId;
    /** 客户ID */
    private Long customerId;
    /** 业务类型 */
    private String bizType;
    /** 业务单据ID */
    private Long bizId;
    /** credit授信合同ID(仅关联) */
    private Long creditContractId;
    /** credit借据ID(仅关联) */
    private Long loanContractId;
    /** 样本类型 */
    private String sampleType;
    /** 样本观察点 */
    private LocalDateTime observationTime;
    /** 观察期开始时间 */
    private LocalDateTime observationStartTime;
    /** 观察期结束时间 */
    private LocalDateTime observationEndTime;
    /** 表现期开始时间 */
    private LocalDateTime performanceStartTime;
    /** 表现期结束时间 */
    private LocalDateTime performanceEndTime;
    /** 样本变量集ID */
    private Long variableSetId;
    /** 样本变量集版本 */
    private String variableSetVersion;
    /** 样本离线数据版本 */
    private String offlineDataVersion;
    /** 观察点变量快照URI */
    private String snapshotUri;
    /** 观察点变量快照SHA-256哈希 */
    private String snapshotHash;
    /** 时点校验状态 */
    private String pointInTimeStatus;
    /** 样本状态 */
    private String sampleStatus;
    /** 被拒绝申请标志 */
    private String rejectFlag;
    /** 独立拒绝推断口径 */
    private String rejectInferenceMethod;
    /** 样本权重 */
    private BigDecimal sampleWeight;
    /** 样本渠道 */
    private String channel;
    /** 样本客群 */
    private String customerGroup;
    /** 备注 */
    private String remark;
    /** 删除标志(0存在 1删除) */
    @TableLogic
    private String delFlag;
}

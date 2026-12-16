package com.folypay.risk.domain.vo;

import com.folypay.risk.domain.RiskSample;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** 风险样本及版本化标签视图对象。 */
@Data
@AutoMapper(target = RiskSample.class)
public class RiskSampleVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    /** 样本ID */ private Long sampleId;
    /** 样本编号 */ private String sampleNo;
    /** 来源决策ID */ private Long decisionId;
    /** 来源事件ID */ private String sourceEventId;
    /** 来源处置ID */ private Long actionId;
    /** 客户ID */ private Long customerId;
    /** 业务类型 */ private String bizType;
    /** 业务单据ID */ private Long bizId;
    /** 授信合同ID */ private Long creditContractId;
    /** 借据ID */ private Long loanContractId;
    /** 样本类型 */ private String sampleType;
    /** 观察点 */ private LocalDateTime observationTime;
    /** 观察期开始 */ private LocalDateTime observationStartTime;
    /** 观察期结束 */ private LocalDateTime observationEndTime;
    /** 表现期开始 */ private LocalDateTime performanceStartTime;
    /** 表现期结束 */ private LocalDateTime performanceEndTime;
    /** 变量集ID */ private Long variableSetId;
    /** 变量集版本 */ private String variableSetVersion;
    /** 离线数据版本 */ private String offlineDataVersion;
    /** 快照URI */ private String snapshotUri;
    /** 快照哈希 */ private String snapshotHash;
    /** 时点校验状态 */ private String pointInTimeStatus;
    /** 样本状态 */ private String sampleStatus;
    /** 拒绝标志 */ private String rejectFlag;
    /** 拒绝推断口径 */ private String rejectInferenceMethod;
    /** 样本权重 */ private BigDecimal sampleWeight;
    /** 渠道 */ private String channel;
    /** 客群 */ private String customerGroup;
    /** 备注 */ private String remark;
    /** 标签历史 */ private List<RiskSampleLabelVo> labels;
    /** 创建者 */ private Long createBy;
    /** 创建时间 */ private LocalDateTime createTime;
    /** 更新者 */ private Long updateBy;
    /** 更新时间 */ private LocalDateTime updateTime;
}

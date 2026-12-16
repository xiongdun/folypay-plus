package com.folypay.risk.domain.vo;

import com.folypay.risk.domain.RiskModelVersion;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 风险模型版本与审批视图对象。 */
@Data
@AutoMapper(target = RiskModelVersion.class)
public class RiskModelVersionVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    /** 模型版本ID */ private Long modelVersionId;
    /** 模型ID */ private Long modelId;
    /** 版本号 */ private String versionNo;
    /** 版本状态 */ private String versionStatus;
    /** 算法类型 */ private String algorithmType;
    /** 变量集ID */ private Long variableSetId;
    /** 变量集版本 */ private String variableSetVersion;
    /** Y定义ID */ private Long yDefId;
    /** 制品类型 */ private String artifactType;
    /** 制品URI */ private String artifactUri;
    /** 制品SHA-256 */ private String artifactHash;
    /** 制品大小 */ private Long artifactSize;
    /** 引擎版本 */ private String engineVersion;
    /** 制品内容 */ private String configJson;
    /** 开发负责人 */ private Long developerId;
    /** 训练范围 */ private String trainingScope;
    /** 训练开始时间 */ private LocalDateTime trainingStartTime;
    /** 训练结束时间 */ private LocalDateTime trainingEndTime;
    /** 训练样本数 */ private Long trainingSampleCount;
    /** 审批状态 */ private String approvalStatus;
    /** 批准人 */ private Long approvedBy;
    /** 批准时间 */ private LocalDateTime approvedTime;
    /** 审批意见 */ private String approvalOpinion;
    /** 部署时间 */ private LocalDateTime deployedTime;
    /** 退役时间 */ private LocalDateTime retiredTime;
    /** 退役原因 */ private String retireReason;
    /** 备注 */ private String remark;
    /** 创建者 */ private Long createBy;
    /** 创建时间 */ private LocalDateTime createTime;
    /** 更新者 */ private Long updateBy;
    /** 更新时间 */ private LocalDateTime updateTime;
}

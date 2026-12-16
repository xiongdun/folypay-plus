package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 不可变风险模型版本及制品登记 risk_model_version。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_model_version")
public class RiskModelVersion extends BaseEntity {

    /** 模型版本ID */
    @TableId(value = "model_version_id")
    private Long modelVersionId;
    /** 模型ID */
    private Long modelId;
    /** 模型版本号 */
    private String versionNo;
    /** 版本状态 */
    private String versionStatus;
    /** 算法类型 */
    private String algorithmType;
    /** 固定变量集ID */
    private Long variableSetId;
    /** 固定变量集版本 */
    private String variableSetVersion;
    /** Y定义版本ID */
    private Long yDefId;
    /** 制品类型 */
    private String artifactType;
    /** 模型制品URI */
    private String artifactUri;
    /** 模型制品SHA-256哈希 */
    private String artifactHash;
    /** 制品大小(字节) */
    private Long artifactSize;
    /** 兼容执行引擎版本 */
    private String engineVersion;
    /** 评分卡或执行器制品内容(JSON) */
    private String configJson;
    /** 开发负责人ID */
    private Long developerId;
    /** 训练数据范围及排除条件(JSON) */
    private String trainingScope;
    /** 训练样本开始时间 */
    private LocalDateTime trainingStartTime;
    /** 训练样本结束时间 */
    private LocalDateTime trainingEndTime;
    /** 训练样本数 */
    private Long trainingSampleCount;
    /** 部署审批状态 */
    private String approvalStatus;
    /** 部署批准人ID */
    private Long approvedBy;
    /** 部署批准时间 */
    private LocalDateTime approvedTime;
    /** 部署审批意见 */
    private String approvalOpinion;
    /** 部署时间 */
    private LocalDateTime deployedTime;
    /** 退役时间 */
    private LocalDateTime retiredTime;
    /** 退役或降级原因 */
    private String retireReason;
    /** 备注 */
    private String remark;
    /** 删除标志(0存在 1删除) */
    @TableLogic
    private String delFlag;
}

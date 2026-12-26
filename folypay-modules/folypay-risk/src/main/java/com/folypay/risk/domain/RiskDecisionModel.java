package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 风险决策模型调用证据 risk_decision_model。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_decision_model")
public class RiskDecisionModel extends BaseEntity {

    /** 模型调用记录ID */
    @TableId(value = "decision_model_id")
    private Long decisionModelId;
    /** 决策ID */
    private Long decisionId;
    /** 节点执行记录ID */
    private Long nodeRecordId;
    /** 技术尝试序号 */
    private Integer attemptNo;
    /** 模型调用顺序 */
    private Integer callSeq;
    /** 模型ID */
    private Long modelId;
    /** 模型版本ID */
    private Long modelVersionId;
    /** 模型编码 */
    private String modelCode;
    /** 模型版本 */
    private String modelVersion;
    /** 本次使用的模型制品URI */
    private String artifactUri;
    /** 本次使用的制品SHA-256哈希 */
    private String artifactHash;
    /** 模型执行引擎版本 */
    private String engineVersion;
    /** 必要输入摘要(JSON) */
    @EncryptField
    private String inputSummary;
    /** 完整加密输入快照URI */
    private String inputUri;
    /** 输入快照SHA-256哈希 */
    private String inputHash;
    /** 输入加密标志(Y/N) */
    private String encryptionFlag;
    /** 输入密级 */
    private String sensitiveLevel;
    /** 模型输出(JSON) */
    private String outputData;
    /** 模型评分 */
    private BigDecimal score;
    /** 模型风险等级 */
    private String riskLevel;
    /** 模型调用状态 */
    private String modelStatus;
    /** 模型原因码 */
    private String reasonCode;
    /** 模型逐项贡献(JSON) */
    private String contributionJson;
    /** 模型降级编码 */
    private String degradeCode;
    /** 调用错误信息 */
    private String errorMsg;
    /** 开始时间 */
    private LocalDateTime startTime;
    /** 结束时间 */
    private LocalDateTime endTime;
    /** 调用耗时(毫秒) */
    private Long costTime;
    /** 备注 */
    private String remark;
    /** 删除标志(0存在 1删除) */
    @TableLogic
    private String delFlag;
}

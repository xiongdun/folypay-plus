package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 风险决策节点证据 risk_decision_node。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_decision_node")
public class RiskDecisionNode extends BaseEntity {

    /** 节点执行记录ID */
    @TableId(value = "node_record_id")
    private Long nodeRecordId;
    /** 决策ID */
    private Long decisionId;
    /** 技术尝试序号 */
    private Integer attemptNo;
    /** 节点执行顺序 */
    private Integer nodeSeq;
    /** 节点编码 */
    private String nodeId;
    /** 节点名称 */
    private String nodeName;
    /** 节点类型 */
    private String nodeType;
    /** 策略节点配置ID */
    private Long strategyNodeId;
    /** 策略版本 */
    private String strategyVersion;
    /** 节点规则制品SHA-256哈希 */
    private String ruleArtifactHash;
    /** 执行模式(ONLINE/SHADOW/REPLAY) */
    private String executionMode;
    /** 节点执行状态 */
    private String nodeStatus;
    /** 输入摘要(JSON) */
    private String inputSummary;
    /** 输出摘要(JSON) */
    private String outputSummary;
    /** 完整加密输入URI */
    private String inputUri;
    /** 完整输入SHA-256哈希 */
    private String inputHash;
    /** 完整输出URI */
    private String outputUri;
    /** 完整输出SHA-256哈希 */
    private String outputHash;
    /** 降级编码 */
    private String degradeCode;
    /** 降级来源 */
    private String degradeSource;
    /** 降级原因 */
    private String degradeReason;
    /** 降级影响范围或变量清单(JSON) */
    private String impactScope;
    /** 错误码 */
    private String errorCode;
    /** 错误信息 */
    private String errorMsg;
    /** 开始时间 */
    private LocalDateTime startTime;
    /** 结束时间 */
    private LocalDateTime endTime;
    /** 执行耗时(毫秒) */
    private Long costTime;
    /** 备注 */
    private String remark;
    /** 删除标志(0存在 1删除) */
    @TableLogic
    private String delFlag;
}

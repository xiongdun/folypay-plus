package com.folypay.risk.domain.vo;

import com.folypay.risk.domain.RiskDecisionNode;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 风险决策节点证据视图对象 risk_decision_node。
 */
@Data
@AutoMapper(target = RiskDecisionNode.class)
public class RiskDecisionNodeVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 节点执行记录ID */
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
    /** 执行模式 */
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
    /** 创建部门 */
    private Long createDept;
    /** 创建者 */
    private Long createBy;
    /** 创建时间 */
    private LocalDateTime createTime;
    /** 更新者 */
    private Long updateBy;
    /** 更新时间 */
    private LocalDateTime updateTime;
}

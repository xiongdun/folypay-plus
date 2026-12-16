package com.folypay.risk.domain.vo;

import com.folypay.risk.domain.RiskStrategyNode;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 风险策略版本节点快照视图对象。
 */
@Data
@AutoMapper(target = RiskStrategyNode.class)
public class RiskStrategyNodeVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 策略节点ID */
    private Long strategyNodeId;
    /** 策略版本ID */
    private Long strategyVersionId;
    /** 节点编码 */
    private String nodeCode;
    /** 节点名称 */
    private String nodeName;
    /** 节点类型 */
    private String nodeType;
    /** 拓扑排序序号 */
    private Integer nodeSeq;
    /** 上游节点编码(JSON数组) */
    private String upstreamCodes;
    /** 结构化路由条件(JSON) */
    private String routeCondition;
    /** 节点结构化配置(JSON) */
    private String configJson;
    /** 节点输出及动作配置(JSON) */
    private String outputConfig;
    /** 规则制品SHA-256哈希 */
    private String ruleArtifactHash;
    /** 节点状态 */
    private String nodeStatus;
    /** 备注 */
    private String remark;
}

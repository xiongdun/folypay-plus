package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 风险策略版本节点快照 risk_strategy_node。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_strategy_node")
public class RiskStrategyNode extends BaseEntity {

    /** 策略节点ID */
    @TableId(value = "strategy_node_id")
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
    /** 节点语义扩展(矩阵默认行、子树版本等JSON) */
    private String nodeSemanticsJson;
    /** 节点异常降级路径(FAIL/MANUAL/WAITING_DATA) */
    private String degradePath;
    /** 节点超时预算(毫秒) */
    private Long timeoutMs;
    /** 规则制品SHA-256哈希 */
    private String ruleArtifactHash;
    /** 节点状态 */
    private String nodeStatus;
    /** 备注 */
    private String remark;
    /** 删除标志(0存在 1删除) */
    @TableLogic
    private String delFlag;
}

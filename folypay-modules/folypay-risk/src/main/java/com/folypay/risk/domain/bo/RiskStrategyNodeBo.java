package com.folypay.risk.domain.bo;

import com.folypay.risk.domain.RiskStrategyNode;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 风险策略节点查询对象；节点内容仅由版本编译快照维护。
 */
@Data
@AutoMapper(target = RiskStrategyNode.class, reverseConvertGenerate = false)
public class RiskStrategyNodeBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 策略节点ID */
    private Long strategyNodeId;
    /** 策略版本ID */
    private Long strategyVersionId;
    /** 节点编码 */
    private String nodeCode;
    /** 节点类型 */
    private String nodeType;
    /** 节点状态 */
    private String nodeStatus;
    /** 查询参数 */
    private Map<String, Object> params = new HashMap<>();
}

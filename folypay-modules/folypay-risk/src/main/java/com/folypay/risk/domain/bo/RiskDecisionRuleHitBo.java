package com.folypay.risk.domain.bo;

import com.folypay.risk.domain.RiskDecisionRuleHit;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 风险规则命中证据业务对象 risk_decision_rule_hit。
 */
@Data
@AutoMapper(target = RiskDecisionRuleHit.class, reverseConvertGenerate = false)
public class RiskDecisionRuleHitBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 规则命中记录ID */
    private Long ruleHitId;
    /** 决策ID */
    private Long decisionId;
    /** 节点执行记录ID */
    private Long nodeRecordId;
    /** 技术尝试序号 */
    private Integer attemptNo;
    /** 规则编码 */
    private String ruleCode;
    /** 规则名称 */
    private String ruleName;
    /** 规则版本 */
    private String ruleVersion;
    /** 规则集编码 */
    private String ruleSetCode;
    /** 规则制品SHA-256哈希 */
    private String ruleArtifactHash;
    /** 结构化条件树(JSON) */
    private String conditionExpr;
    /** 命中标志(Y/N) */
    private String hitFlag;
    /** 规则结果 */
    private String hitResult;
    /** 内部原因码 */
    private String reasonCode;
    /** 客户本地化文案键 */
    private String customerMessageKey;
    /** 命中依据及操作数快照(JSON) */
    private String evidenceData;
    /** 合规硬限制标志(Y/N) */
    private String hardStopFlag;
    /** 允许人工推翻标志(Y/N) */
    private String overrideAllowedFlag;
    /** 命中计算时间 */
    private LocalDateTime hitTime;
    /** 备注 */
    private String remark;
    /** 查询参数 */
    private Map<String, Object> params = new HashMap<>();
}

package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 风险规则命中证据 risk_decision_rule_hit。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_decision_rule_hit")
public class RiskDecisionRuleHit extends BaseEntity {

    /** 规则命中记录ID */
    @TableId(value = "rule_hit_id")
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
    /** 规则显式优先级 */
    private Integer rulePriority;
    /** 互斥组编码 */
    private String mutexGroup;
    /** 规则输出分层处置(JSON) */
    private String dispositionJson;
    /** 命中计算时间 */
    private LocalDateTime hitTime;
    /** 备注 */
    private String remark;
    /** 删除标志(0存在 1删除) */
    @TableLogic
    private String delFlag;
}

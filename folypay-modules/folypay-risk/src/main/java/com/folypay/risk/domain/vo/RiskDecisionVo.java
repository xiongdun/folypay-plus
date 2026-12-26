package com.folypay.risk.domain.vo;

import com.folypay.common.sensitive.annotation.Sensitive;
import com.folypay.common.sensitive.core.SensitiveStrategy;
import com.folypay.risk.domain.RiskDecision;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 风险决策视图对象 risk_decision。
 */
@Data
@AutoMapper(target = RiskDecision.class)
public class RiskDecisionVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 决策ID */
    private Long decisionId;
    /** 决策场景编码 */
    private String sceneCode;
    /** 请求流水号 */
    private String requestId;
    /** 原决策ID */
    private Long originalDecisionId;
    /** 决策域 */
    private String decisionDomain;
    /** 业务类型 */
    private String bizType;
    /** 业务单据ID */
    private Long bizId;
    /** 业务单据号 */
    private String bizNo;
    /** 客户ID */
    private Long customerId;
    /** 产品ID */
    private Long productId;
    /** 业务渠道 */
    private String channel;
    /** 客群编码 */
    private String customerGroup;
    private String storeCode;
    /** 请求接收时间 */
    private LocalDateTime requestTime;
    /** 业务决策时点 */
    private LocalDateTime decisionTime;
    /** 处理状态 */
    private String processStatus;
    /** 风险业务结果 */
    private String riskResult;
    /** 最终结论标记(Y/N) */
    private String finalFlag;
    /** 综合风险评分 */
    private BigDecimal riskScore;
    /** 反欺诈评分 */
    private BigDecimal fraudScore;
    /** 风险等级 */
    private String riskLevel;
    /** 内部原因码(JSON数组) */
    private String reasonCodes;
    /** 客户本地化文案键 */
    private String customerMessageKey;
    /** 建议风险额度 */
    private BigDecimal suggestAmount;
    /** 币种 */
    private String currency;
    /** 建议期限(期数) */
    private Integer suggestTerm;
    /** 建议年利率 */
    private BigDecimal suggestInterestRate;
    /** 建议CAT总年化成本 */
    private BigDecimal suggestCatRate;
    /** 建议首付比例 */
    private BigDecimal suggestDownPaymentRate;
    /** 建议首付金额 */
    private BigDecimal suggestDownPaymentAmount;
    /** 建议最早放款时间 */
    private LocalDateTime earliestDisburseTime;
    /** 分层处置与建议值(JSON) */
    @Sensitive(strategy = SensitiveStrategy.CLEAR_TO_NULL, perms = "risk:decision:sensitive")
    private String dispositionJson;
    /** 决策整体时延预算(毫秒) */
    private Long latencyBudgetMs;
    /** 等待数据原因编码 */
    private String waitReason;
    /** 策略ID */
    private Long strategyId;
    /** 固定的策略版本 */
    private String strategyVersion;
    /** 固定的策略发布ID */
    private Long releaseId;
    /** 变量集ID */
    private Long variableSetId;
    /** 固定的变量集版本 */
    private String variableSetVersion;
    /** 固定的离线数据版本 */
    private String offlineDataVersion;
    /** 决策引擎版本 */
    private String engineVersion;
    /** 规则制品SHA-256哈希 */
    private String ruleArtifactHash;
    /** 规范化请求报文SHA-256哈希 */
    private String requestHash;
    /** 加密上下文快照URI */
    private String snapshotUri;
    /** 上下文快照SHA-256哈希 */
    private String snapshotHash;
    /** 数据密级 */
    private String sensitiveLevel;
    /** 主要降级编码 */
    private String degradeCode;
    /** 降级摘要(JSON) */
    private String degradeDetail;
    /** 执行模式 */
    private String executionMode;
    /** 当前技术尝试序号 */
    private Integer attemptNo;
    /** 技术错误码 */
    private String errorCode;
    /** 技术错误信息 */
    private String errorMsg;
    /** 执行开始时间 */
    private LocalDateTime startTime;
    /** 执行结束时间 */
    private LocalDateTime endTime;
    /** 总耗时(毫秒) */
    private Long costTime;
    /** 归档状态 */
    private String archiveStatus;
    /** 归档证据URI */
    private String archiveUri;
    /** 归档时间 */
    private LocalDateTime archiveTime;
    /** 留存截止时间 */
    private LocalDateTime retentionUntil;
    /** 链路追踪ID */
    private String traceId;
    /** 乐观锁 */
    private Integer version;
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

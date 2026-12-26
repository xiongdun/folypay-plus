package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 风险决策主记录 risk_decision。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_decision")
public class RiskDecision extends BaseEntity {

    /** 决策ID */
    @TableId(value = "decision_id")
    private Long decisionId;
    /** 决策场景编码 */
    private String sceneCode;
    /** 决策域(CREDIT/LOAN/LIMIT_ADJUST/POSTLOAN/FRAUD) */
    private String decisionDomain;
    /** 请求流水号，与场景组成业务唯一键 */
    private String requestId;
    /** 重新评估关联的原决策ID */
    private Long originalDecisionId;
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
    /** 分层处置及建议值(JSON) */
    private String dispositionJson;
    /** 建议首付比例 */
    private BigDecimal suggestDownPaymentRate;
    /** 建议首付金额 */
    private BigDecimal suggestDownPaymentAmount;
    /** 建议最早放款时间 */
    private LocalDateTime earliestDisburseTime;
    /** 决策时延预算(毫秒) */
    private Long latencyBudgetMs;
    /** 等待原因编码 */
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
    /** 执行模式(REAL/SHADOW/REPLAY/MOCK) */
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
    @Version
    private Integer version;
    /** 备注 */
    private String remark;
    /** 删除标志(0存在 1删除) */
    @TableLogic
    private String delFlag;
}

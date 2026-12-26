package com.folypay.risk.api.domain;

import lombok.Data;

import java.io.Serial;
import java.time.LocalDateTime;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 风险决策响应
 *
 * @author xiongdun
 * @since 2026/12/15
 */
@Data
public class RemoteRiskDecisionVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 决策ID
     */
    private Long decisionId;

    /**
     * 请求流水号，用于跨服务结果恢复与对账
     */
    private String requestId;

    /**
     * 处理状态，与风险业务结果分离
     */
    private String processStatus;

    /**
     * 风险结果(PASS/REJECT/MANUAL/SUPPLEMENT)
     */
    private String riskResult;

    /**
     * 是否为最终业务结论，缺省时按非最终结论处理
     */
    private Boolean finalFlag = Boolean.FALSE;

    /**
     * 风险评分
     */
    private BigDecimal riskScore;

    /**
     * 反欺诈评分
     */
    private BigDecimal fraudScore;

    /**
     * 风险等级
     */
    private String riskGrade;

    /**
     * 建议额度
     */
    private BigDecimal suggestAmount;

    /**
     * 建议定价
     */
    private BigDecimal suggestRate;

    /**
     * 原因码列表
     */
    private List<String> reasonCodes = new ArrayList<>();

    /**
     * 本次决策固定的版本信息
     */
    private RemoteRiskDecisionVersion versions;

    /**
     * 重新评估关联的原决策ID
     */
    private Long originalDecisionId;

    /**
     * 分层处置建议
     */
    private List<RemoteRiskDisposition> dispositions = new ArrayList<>();

    /**
     * 风险额度、期限、利率、首付与最早放款时间建议
     */
    private RemoteRiskSuggestion suggestion;

    /**
     * 降级编码
     */
    private String degradeCode;

    /**
     * 总耗时(毫秒)
     */
    private Long totalCostMs;

    /**
     * 本次决策整体时延预算(毫秒)
     */
    private Long latencyBudgetMs;

    /**
     * 等待数据原因编码
     */
    private String waitReason;

    /** 当前复审任务最近一次补件要求的项目编码,如INCOME/IDENTITY */
    private List<String> supplementItems = new ArrayList<>();

    /** 当前复审动作的真实补件截止时间 */
    private LocalDateTime supplementDeadline;

    /** 当前复审任务处理或补件截止时间 */
    private LocalDateTime dueTime;

    /** 当前复审任务真实状态,如WAITING_SUPPLEMENT/TIMEOUT */
    private String reviewStatus;

    /**
     * 扩展字段
     */
    private Map<String, Object> extensions = new LinkedHashMap<>();

}

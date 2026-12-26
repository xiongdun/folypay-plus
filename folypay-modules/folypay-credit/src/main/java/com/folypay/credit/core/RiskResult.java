package com.folypay.credit.core;

import com.folypay.risk.api.domain.RemoteRiskDecisionVersion;
import com.folypay.risk.api.domain.RemoteRiskDisposition;
import com.folypay.risk.api.domain.RemoteRiskSuggestion;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 风控决策结果
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RiskResult {

    /**
     * 风险决策ID
     */
    private Long decisionId;

    /**
     * 请求流水号
     */
    private String requestId;

    /** credit Outbox 回写事件编号，仅用于本地审计关联 */
    private String eventId;

    /**
     * 处理状态，与风险业务结果分离
     */
    private String processStatus;

    /**
     * 风险结果(PASS通过 REJECT拒绝 MANUAL人工复审 SUPPLEMENT补件)
     */
    private String riskResult;

    /**
     * 是否为最终业务结论
     */
    private Boolean finalFlag;

    /**
     * 风险评分
     */
    private BigDecimal score;

    /**
     * 反欺诈评分
     */
    private BigDecimal fraudScore;

    /**
     * 风险等级
     */
    private String grade;

    /**
     * 原因码列表
     */
    private List<String> reasons = new ArrayList<>();

    /**
     * 建议额度
     */
    private BigDecimal suggestAmount;

    /**
     * 建议定价
     */
    private BigDecimal rate;

    /**
     * 本次决策固定的版本信息
     */
    private RemoteRiskDecisionVersion versions;

    /**
     * 降级编码
     */
    private String degrade;

    /**
     * 总耗时(毫秒)
     */
    private Long cost;

    /** 当前补件动作条目、期限与审核状态，仅供只读旅程投影。 */
    private List<String> supplementItems = new ArrayList<>();
    private LocalDateTime supplementDeadline;
    private LocalDateTime dueTime;
    private String reviewStatus;

    /** 分层处置建议，按优先级排列 */
    private List<RemoteRiskDisposition> dispositions = new ArrayList<>();

    /** 风险额度、期限、利率、首付与最早放款时间建议 */
    private RemoteRiskSuggestion suggestion;

    /** 风险扩展字段，例如客户文案键 */
    private Map<String, Object> extensions = new LinkedHashMap<>();

    /**
     * 保留原有构造方式，供显式构造结果及测试使用。
     *
     * @param score  风险评分
     * @param result 风险结果
     */
    public RiskResult(Integer score, String result) {
        this(score != null ? BigDecimal.valueOf(score) : null, result);
    }

    /**
     * 使用评分和风险结果构造最终结论。
     *
     * @param score  风险评分
     * @param result 风险结果
     */
    public RiskResult(BigDecimal score, String result) {
        this.score = score;
        this.riskResult = result;
        this.processStatus = "SUCCESS";
        this.finalFlag = Boolean.TRUE;
    }

    /**
     * 显式构造通过结果；生产服务是否启用模拟实现由 risk.client.mode 控制。
     *
     * @param score 风险评分
     * @return 最终通过结果
     */
    public static RiskResult pass(Integer score) {
        return new RiskResult(score, "PASS");
    }

    /**
     * 显式构造拒绝结果。
     *
     * @param score 风险评分
     * @return 最终拒绝结果
     */
    public static RiskResult reject(Integer score) {
        return new RiskResult(score, "REJECT");
    }

    /** 风险等级，优先取建议中的等级。 */
    public String effectiveRiskGrade() {
        if (suggestion != null && suggestion.getRiskGrade() != null && !suggestion.getRiskGrade().isBlank()) {
            return suggestion.getRiskGrade();
        }
        return grade;
    }

    /** 主处置码，按优先级取首个非空处置，缺省回退风险结果。 */
    public String primaryDispositionCode() {
        RemoteRiskDisposition primary = primaryDisposition();
        return primary != null && primary.getCode() != null && !primary.getCode().isBlank()
            ? primary.getCode() : riskResult;
    }

    /** 优先级最高的主处置。 */
    public RemoteRiskDisposition primaryDisposition() {
        if (dispositions == null || dispositions.isEmpty()) {
            return null;
        }
        return dispositions.stream()
            .filter(item -> item != null && item.getCode() != null && !item.getCode().isBlank())
            .min(Comparator.comparing(item -> item.getPriority() == null ? Integer.MAX_VALUE : item.getPriority()))
            .orElse(null);
    }

    /** 所有处置码，按优先级排序。 */
    public List<String> dispositionCodes() {
        if (dispositions == null) {
            return List.of();
        }
        return dispositions.stream()
            .filter(item -> item != null && item.getCode() != null && !item.getCode().isBlank())
            .sorted(Comparator.comparing(item -> item.getPriority() == null ? Integer.MAX_VALUE : item.getPriority()))
            .map(RemoteRiskDisposition::getCode).toList();
    }

    /** 建议额度，优先取新 suggestion 结构。 */
    public BigDecimal effectiveSuggestAmount() {
        if (suggestion != null && suggestion.getAmount() != null) {
            return suggestion.getAmount();
        }
        return suggestAmount;
    }

    /** 建议期限，来自 suggestion。 */
    public Integer suggestTerm() {
        return suggestion == null ? null : suggestion.getTerm();
    }

    /** 建议利率，优先取新 suggestion 结构。 */
    public BigDecimal effectiveSuggestRate() {
        if (suggestion != null && suggestion.getRate() != null) {
            return suggestion.getRate();
        }
        return rate;
    }

    /** 建议首付比例。 */
    public BigDecimal suggestDownPaymentRate() {
        return suggestion == null ? null : suggestion.getDownPaymentRate();
    }

    /** 建议首付金额。 */
    public BigDecimal suggestDownPaymentAmount() {
        return suggestion == null ? null : suggestion.getDownPaymentAmount();
    }

    /** 建议最早放款时间，优先 suggestion，其次处置参数。 */
    public LocalDateTime effectiveEarliestDisburseTime() {
        if (suggestion != null && suggestion.getEarliestDisburseTime() != null) {
            return suggestion.getEarliestDisburseTime();
        }
        if (dispositions == null) {
            return null;
        }
        for (RemoteRiskDisposition disposition : dispositions) {
            if (disposition == null || disposition.getParameters() == null) {
                continue;
            }
            Object value = disposition.getParameters().get("earliestDisburseTime");
            if (value == null) {
                value = disposition.getParameters().get("delayUntil");
            }
            LocalDateTime parsed = parseTime(value);
            if (parsed != null) {
                return parsed;
            }
            Object delayDays = disposition.getParameters().get("delayDays");
            if (delayDays != null) {
                try {
                    return LocalDateTime.now().plusDays(Long.parseLong(delayDays.toString()));
                } catch (NumberFormatException ignored) {
                    // 非法延迟天数不作为放款时间依据
                }
            }
        }
        return null;
    }

    /** 客户可见文案键，来自扩展字段，不暴露内部阈值或名单模型细节。 */
    public String customerMessageKey() {
        Object value = extensions == null ? null : extensions.get("customerMessageKey");
        return value == null ? null : value.toString();
    }

    private LocalDateTime parseTime(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof LocalDateTime time) {
            return time;
        }
        try {
            return LocalDateTime.parse(value.toString());
        } catch (RuntimeException exception) {
            return null;
        }
    }

    /**
     * 兼容原有结果读取方式。
     *
     * @return 风险结果
     */
    public String getResult() {
        return riskResult;
    }

    /**
     * 兼容原有结果写入方式。
     *
     * @param result 风险结果
     */
    public void setResult(String result) {
        this.riskResult = result;
    }

    /**
     * 构造可重试技术失败，不伪造客户风险拒绝。
     *
     * @param requestId 原请求流水号
     * @param reason 技术失败原因
     * @return 技术失败结果
     */
    public static RiskResult technicalFailure(String requestId, String reason) {
        RiskResult result = new RiskResult();
        result.setRequestId(requestId);
        result.setProcessStatus("FAIL");
        result.setRiskResult("FAIL");
        result.setFinalFlag(Boolean.FALSE);
        result.setReasons(new ArrayList<>(List.of(reason == null ? "RISK_TECHNICAL_FAILURE" : reason)));
        return result;
    }

}

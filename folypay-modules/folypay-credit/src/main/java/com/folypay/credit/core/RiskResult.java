package com.folypay.credit.core;

import com.folypay.risk.api.domain.RemoteRiskDecisionVersion;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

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

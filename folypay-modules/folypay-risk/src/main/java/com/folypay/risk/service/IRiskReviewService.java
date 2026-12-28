package com.folypay.risk.service;

import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskReviewTask;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 风险人工复审结论、补件与恢复服务。
 */
public interface IRiskReviewService {

    /** 提交首次人工意见，任务进入待双人复核状态。 */
    RiskDecision completeReview(Long decisionId, Long reviewTaskId, String finalResult,
                                String reasonCode, String opinion, Long operatorId, String operatorName);

    /** 由不同人员复核并形成最终结论，重复提交返回已有结果。 */
    RiskDecision secondReview(Long decisionId, Long reviewTaskId, String finalResult,
                              String reasonCode, String opinion, Long operatorId, String operatorName);

    /** 登记补件项目、材料和截止时间。 */
    RiskReviewTask requestSupplement(Long reviewTaskId, List<String> items, String supplementUri,
                                     LocalDateTime deadline, String opinion, Long operatorId, String operatorName);

    /** 提交补件材料并返回原任务继续复审。 */
    RiskReviewTask submitSupplement(Long reviewTaskId, List<String> items, String supplementUri,
                                    String opinion, Long operatorId, String operatorName);

    /** 使用新请求流水号重新评估，并通过原决策ID保留关联。 */
    RemoteRiskDecisionVo reassess(Long reviewTaskId, RemoteRiskDecisionBo request,
                                  Long operatorId, String operatorName);

    /** 异步受理重新评估，立即返回决策编号与处理状态。 */
    default RemoteRiskDecisionVo reassessAsync(Long reviewTaskId, RemoteRiskDecisionBo request,
                                               Long operatorId, String operatorName) {
        return reassess(reviewTaskId, request, operatorId, operatorName);
    }

    /** 关闭已到期的补件任务并返回本次关闭数量。 */
    int closeExpiredSupplements(LocalDateTime now, int limit);

    /** 为人工最终结果恢复同一确定性 Outbox 事件。 */
    RiskDecision recoverFinalResult(Long reviewTaskId);
}

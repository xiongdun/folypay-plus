package com.folypay.risk.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.risk.core.decision.DecisionRouteSnapshot;
import com.folypay.risk.core.strategy.ShadowDiffSummary;
import com.folypay.risk.core.strategy.StrategyExecutionResult;
import com.folypay.risk.core.strategy.StrategyExecutionSession;
import com.folypay.risk.core.strategy.StrategyGuardrailMetrics;
import com.folypay.risk.core.strategy.StrategyGuardrailResult;
import com.folypay.risk.core.strategy.StrategyRouteContext;
import com.folypay.risk.core.strategy.StrategyShadowResult;
import com.folypay.risk.domain.RiskExperiment;
import com.folypay.risk.domain.bo.RiskStrategyReleaseBo;
import com.folypay.risk.domain.bo.RiskStrategyRollbackBo;
import com.folypay.risk.domain.vo.RiskStrategyReleaseVo;
import com.folypay.risk.domain.vo.RiskStrategyShadowDiffVo;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 风险策略发布、灰度路由、护栏和回滚服务。
 */
public interface IRiskStrategyReleaseService {

    /** 按发布ID查询 */
    RiskStrategyReleaseVo queryById(Long releaseId);

    /** 分页查询发布记录 */
    PageResult<RiskStrategyReleaseVo> queryPageList(RiskStrategyReleaseBo bo, PageQuery pageQuery);

    /** 查询发布记录 */
    List<RiskStrategyReleaseVo> queryList(RiskStrategyReleaseBo bo);

    /** 查询策略发布历史 */
    List<RiskStrategyReleaseVo> queryByStrategyId(Long strategyId);

    /** 创建待审批发布申请 */
    RiskStrategyReleaseVo createRelease(RiskStrategyReleaseBo bo);

    /** 复核门禁并批准发布 */
    RiskStrategyReleaseVo approve(Long releaseId, String approver, String opinion);

    /** 按计划生效时间激活发布 */
    RiskStrategyReleaseVo activate(Long releaseId);

    /** 在指定时点激活发布，供确定性测试和调度调用 */
    RiskStrategyReleaseVo activateAt(Long releaseId, LocalDateTime activationTime);

    /** 激活所有已批准且到达计划生效时间的发布 */
    int activateDueReleases(LocalDateTime now);

    /** 暂停继续放量 */
    RiskStrategyReleaseVo pause(Long releaseId);

    /** 停止发布 */
    RiskStrategyReleaseVo stop(Long releaseId);

    /** 创建指向有效历史版本的新回滚发布记录 */
    RiskStrategyReleaseVo createRollback(Long currentReleaseId, RiskStrategyRollbackBo bo);

    /** 执行护栏，越界时告警并暂停继续放量 */
    StrategyGuardrailResult evaluateGuardrail(Long releaseId, StrategyGuardrailMetrics metrics);

    /** 自动采集决策证据护栏指标并判断是否暂停及回滚 */
    StrategyGuardrailResult evaluateGuardrailAutomatically(Long releaseId, LocalDateTime startTime,
                                                            LocalDateTime endTime);

    /** 在单笔决策开始时固定发布ID及编译版本 */
    StrategyExecutionSession beginDecision(Long strategyId, StrategyRouteContext context);

    /** 使用代际路由快照在单笔决策开始时固定发布ID及编译版本 */
    StrategyExecutionSession beginDecision(Long strategyId, StrategyRouteContext context,
                                           DecisionRouteSnapshot snapshot);

    /** 使用固定会话执行主策略并记录全部影子差异 */
    StrategyExecutionResult executeDecision(StrategyExecutionSession session, Map<String, ?> variables);

    /** 保存影子结果与冠军差异，不影响主结论 */
    void recordShadowDiff(Long releaseId, StrategyShadowResult shadowResult);

    /** 查询影子逐请求差异样本 */
    List<RiskStrategyShadowDiffVo> queryShadowDiff(Long releaseId, LocalDateTime startTime, LocalDateTime endTime);

    /** 按版本、产品、渠道、时间聚合影子差异 */
    ShadowDiffSummary summarizeShadowDiff(Long releaseId, LocalDateTime startTime, LocalDateTime endTime);

    /** 实验审批通过后，通过新ONLINE发布替换冠军 */
    RiskStrategyReleaseVo promoteChallenger(RiskExperiment experiment, String approver, String opinion);
}

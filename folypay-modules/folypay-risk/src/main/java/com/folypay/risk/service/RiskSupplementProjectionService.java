package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import com.folypay.risk.domain.RiskReviewAction;
import com.folypay.risk.domain.RiskReviewTask;
import com.folypay.risk.mapper.RiskReviewActionMapper;
import com.folypay.risk.mapper.RiskReviewTaskMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

/**
 * 已有风险决策的补件只读投影,不触发决策、重评或状态变更。
 *
 * @author xiongdun
 * @since 2026/12/19
 */
@Service
@RequiredArgsConstructor
public class RiskSupplementProjectionService {

    private final RiskReviewTaskMapper reviewTaskMapper;
    private final RiskReviewActionMapper reviewActionMapper;
    private final JsonMapper jsonMapper;

    /**
     * 按决策ID读取当前复审任务及最近一次补件要求。
     *
     * @param response 已存在的决策远程摘要
     */
    public void fill(RemoteRiskDecisionVo response) {
        if (response == null || response.getDecisionId() == null) {
            return;
        }
        List<RiskReviewTask> tasks = reviewTaskMapper.selectList(QueryBuilder.lambda(RiskReviewTask.class)
            .eq(RiskReviewTask::getDecisionId, response.getDecisionId())
            .orderByDesc(RiskReviewTask::getReviewTaskId)
            .build());
        if (tasks.isEmpty()) {
            return;
        }
        RiskReviewTask task = tasks.getFirst();
        response.setReviewStatus(task.getTaskStatus());
        response.setDueTime(task.getDueTime());
        List<RiskReviewAction> actions = reviewActionMapper.selectList(QueryBuilder.lambda(RiskReviewAction.class)
            .eq(RiskReviewAction::getReviewTaskId, task.getReviewTaskId())
            .eq(RiskReviewAction::getDecisionId, response.getDecisionId())
            .eq(RiskReviewAction::getActionType, "REQUEST_SUPPLEMENT")
            .orderByDesc(RiskReviewAction::getActionSeq)
            .orderByDesc(RiskReviewAction::getActionId)
            .build());
        if (actions.isEmpty()) {
            return;
        }
        RiskReviewAction latest = actions.getFirst();
        response.setSupplementDeadline(latest.getSupplementDeadline());
        response.setSupplementItems(parseItems(latest.getSupplementItems()));
    }

    private List<String> parseItems(String items) {
        if (items == null || items.isBlank()) {
            return List.of();
        }
        try {
            return jsonMapper.readValue(items, new TypeReference<>() {
            });
        } catch (RuntimeException exception) {
            throw new ServiceException("既有补件清单格式错误");
        }
    }
}

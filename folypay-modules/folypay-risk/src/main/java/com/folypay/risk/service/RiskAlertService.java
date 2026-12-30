package com.folypay.risk.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskAction;
import com.folypay.risk.domain.RiskAlert;
import com.folypay.risk.domain.RiskEvent;
import com.folypay.risk.domain.bo.RiskAlertActionBo;
import com.folypay.risk.domain.bo.RiskAlertBo;
import com.folypay.risk.domain.bo.RiskAlertStatusBo;
import com.folypay.risk.domain.vo.RiskActionVo;
import com.folypay.risk.domain.vo.RiskAlertVo;
import com.folypay.risk.enums.ActionType;
import com.folypay.risk.event.RiskActionApplicationService;
import com.folypay.risk.mapper.RiskActionMapper;
import com.folypay.risk.mapper.RiskAlertMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 风险预警管理、人工处置入口及回执查询。 */
@Service
@RequiredArgsConstructor
public class RiskAlertService {

    private final RiskAlertMapper alertMapper;
    private final RiskActionMapper actionMapper;
    private final RiskActionApplicationService actionService;
    private final JsonMapper jsonMapper;

    public PageResult<RiskAlertVo> queryPageList(RiskAlertBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<RiskAlert> query = QueryBuilder.lambda(RiskAlert.class)
            .likeIfText(RiskAlert::getAlertNo, bo.getAlertNo())
            .eqIfPresent(RiskAlert::getCustomerId, bo.getCustomerId())
            .eqIfPresent(RiskAlert::getLoanContractId, bo.getLoanContractId())
            .eqIfText(RiskAlert::getAlertLevel, bo.getAlertLevel())
            .eqIfText(RiskAlert::getAlertStatus, bo.getAlertStatus())
            .eqIfText(RiskAlert::getStrategyVersion, bo.getStrategyVersion())
            .orderByDesc(RiskAlert::getLastAlertTime)
            .orderByDesc(RiskAlert::getAlertId)
            .build();
        Page<RiskAlertVo> result = alertMapper.selectVoPage(pageQuery.build(), query);
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    public RiskAlertVo queryById(Long alertId) {
        return alertMapper.selectVoById(alertId);
    }

    /** 人工状态变更保留前后状态和原因轨迹。 */
    @Transactional(rollbackFor = Exception.class)
    public RiskAlertVo changeStatus(Long alertId, RiskAlertStatusBo bo) {
        RiskAlert alert = requiredAlert(alertId);
        alert.setPreviousStatus(alert.getAlertStatus());
        alert.setPreviousLevel(alert.getAlertLevel());
        alert.setAlertStatus(bo.getStatus());
        alert.setLastChangeReason(bo.getReason());
        alert.setLastAlertTime(LocalDateTime.now());
        alert.setClosedTime("CLOSED".equals(bo.getStatus()) ? LocalDateTime.now() : null);
        appendHistory(alert, bo.getReason());
        alertMapper.updateById(alert);
        return alertMapper.selectVoById(alertId);
    }

    /** 创建需审批的人工处置，沿用现有幂等请求号和回执状态机。 */
    @Transactional(rollbackFor = Exception.class)
    public RiskActionVo createAction(Long alertId, RiskAlertActionBo bo, Long operatorId) {
        RiskAlert alert = requiredAlert(alertId);
        ActionType actionType;
        try {
            actionType = ActionType.valueOf(bo.getActionType());
        } catch (IllegalArgumentException exception) {
            throw new ServiceException("不支持的风险处置类型:" + bo.getActionType());
        }
        alert.setLastChangeReason(bo.getReason());
        RiskEvent event = new RiskEvent();
        event.setEventId(alert.getSourceEventId() == null ? "MANUAL-" + alertId : alert.getSourceEventId());
        event.setCustomerId(alert.getCustomerId());
        event.setCreditContractId(alert.getCreditContractId());
        event.setLoanContractId(alert.getLoanContractId());
        RiskAction action = actionService.create(alert, event, actionType, "COMMAND", "PENDING", null);
        actionService.approve(action.getActionId(), operatorId);
        return MapstructUtils.convert(actionMapper.selectById(action.getActionId()), RiskActionVo.class);
    }

    public List<RiskActionVo> listActions(Long alertId) {
        return MapstructUtils.convert(actionService.listByAlert(alertId), RiskActionVo.class);
    }

    public RiskActionVo retry(String actionRequestId) {
        return MapstructUtils.convert(actionService.dispatch(requiredAction(actionRequestId).getActionId()), RiskActionVo.class);
    }

    public RiskActionVo reconcile(String actionRequestId) {
        return MapstructUtils.convert(actionService.reconcile(actionRequestId), RiskActionVo.class);
    }

    private RiskAlert requiredAlert(Long alertId) {
        RiskAlert alert = alertMapper.selectById(alertId);
        if (alert == null) {
            throw new ServiceException("风险预警不存在:" + alertId);
        }
        return alert;
    }

    private RiskAction requiredAction(String actionRequestId) {
        RiskAction action = actionMapper.selectOne(Wrappers.<RiskAction>lambdaQuery()
            .eq(RiskAction::getActionRequestId, actionRequestId));
        if (action == null) {
            throw new ServiceException("风险处置不存在:" + actionRequestId);
        }
        return action;
    }

    @SuppressWarnings("unchecked")
    private void appendHistory(RiskAlert alert, String reason) {
        List<Object> levels = readHistory(alert.getLevelHistory());
        List<Object> statuses = readHistory(alert.getStatusHistory());
        String now = LocalDateTime.now().toString();
        levels.add(Map.of("level", alert.getAlertLevel(), "previous", alert.getPreviousLevel(),
            "eventId", "MANUAL", "time", now));
        statuses.add(Map.of("status", alert.getAlertStatus(), "previous", alert.getPreviousStatus(),
            "eventId", "MANUAL", "reason", reason, "time", now));
        alert.setLevelHistory(jsonMapper.writeValueAsString(levels));
        alert.setStatusHistory(jsonMapper.writeValueAsString(statuses));
    }

    @SuppressWarnings("unchecked")
    private List<Object> readHistory(String content) {
        if (content == null || content.isBlank()) {
            return new ArrayList<>();
        }
        List<Object> parsed = jsonMapper.readValue(content, List.class);
        return parsed == null ? new ArrayList<>() : new ArrayList<>(parsed);
    }
}

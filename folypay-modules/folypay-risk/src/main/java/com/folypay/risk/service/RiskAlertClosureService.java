package com.folypay.risk.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.domain.RiskAlert;
import com.folypay.risk.domain.bo.RiskAlertClosureBo;
import com.folypay.risk.domain.vo.RiskAlertVo;
import com.folypay.risk.mapper.RiskAlertMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** 运营告警处理闭环：确认、定位、处理、恢复复核与复盘，保留处理人、时间与审计轨迹。 */
@Service
@RequiredArgsConstructor
public class RiskAlertClosureService {

    private static final Set<String> CATEGORIES = Set.of("SYSTEM", "BUSINESS", "FRAUD", "DATA_QUALITY");

    private final RiskAlertMapper alertMapper;
    private final JsonMapper jsonMapper;

    @Transactional(rollbackFor = Exception.class)
    public RiskAlertVo confirm(Long alertId, RiskAlertClosureBo bo, Long operatorId, String operatorName) {
        RiskAlert alert = requiredOpen(alertId);
        String category = StringUtils.blankToDefault(bo == null ? null : bo.getCategory(), "")
            .trim().toUpperCase(Locale.ROOT);
        if (!CATEGORIES.contains(category)) {
            throw new ServiceException("告警类别仅支持SYSTEM、BUSINESS、FRAUD或DATA_QUALITY");
        }
        LocalDateTime now = LocalDateTime.now();
        alert.setAlertCategory(category);
        alert.setConfirmedBy(operatorId);
        alert.setConfirmedByName(StringUtils.blankToDefault(operatorName, ""));
        alert.setConfirmedTime(now);
        alert.setAlertStatus("ACKNOWLEDGED");
        alert.setLastChangeReason(note(bo, "告警确认"));
        appendHistory(alert, "CONFIRM", operatorId, operatorName, note(bo, "告警确认"), now);
        alertMapper.updateById(alert);
        return alertMapper.selectVoById(alertId);
    }

    @Transactional(rollbackFor = Exception.class)
    public RiskAlertVo locate(Long alertId, RiskAlertClosureBo bo, Long operatorId, String operatorName) {
        RiskAlert alert = requiredOpen(alertId);
        if (alert.getConfirmedTime() == null) {
            throw new ServiceException("告警尚未确认，不能定位");
        }
        if (bo == null || StringUtils.isBlank(bo.getReason())) {
            throw new ServiceException("告警定位原因不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        alert.setLocatedBy(operatorId);
        alert.setLocatedByName(StringUtils.blankToDefault(operatorName, ""));
        alert.setLocatedTime(now);
        alert.setLocatedReason(bo.getReason().trim());
        alert.setLocatedVersion(StringUtils.blankToDefault(bo.getLocatedVersion(), ""));
        alert.setLastChangeReason(bo.getReason().trim());
        appendHistory(alert, "LOCATE", operatorId, operatorName, bo.getReason().trim(), now);
        alertMapper.updateById(alert);
        return alertMapper.selectVoById(alertId);
    }

    @Transactional(rollbackFor = Exception.class)
    public RiskAlertVo handle(Long alertId, RiskAlertClosureBo bo, Long operatorId, String operatorName) {
        RiskAlert alert = requiredOpen(alertId);
        if (alert.getLocatedTime() == null) {
            throw new ServiceException("告警尚未定位，不能处理");
        }
        if (bo == null || StringUtils.isBlank(bo.getAction())) {
            throw new ServiceException("告警处理动作不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        alert.setHandledBy(operatorId);
        alert.setHandledByName(StringUtils.blankToDefault(operatorName, ""));
        alert.setHandledTime(now);
        alert.setHandledAction(bo.getAction().trim());
        alert.setAlertStatus("HANDLING");
        alert.setLastChangeReason(bo.getAction().trim());
        appendHistory(alert, "HANDLE", operatorId, operatorName, bo.getAction().trim(), now);
        alertMapper.updateById(alert);
        return alertMapper.selectVoById(alertId);
    }

    @Transactional(rollbackFor = Exception.class)
    public RiskAlertVo verifyRecovery(Long alertId, RiskAlertClosureBo bo, Long operatorId, String operatorName) {
        RiskAlert alert = requiredOpen(alertId);
        if (alert.getHandledTime() == null) {
            throw new ServiceException("告警尚未处理，不能恢复复核");
        }
        if (bo == null || StringUtils.isBlank(bo.getResult())) {
            throw new ServiceException("恢复复核结果不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        boolean recovered = Boolean.TRUE.equals(bo.getRecovered());
        alert.setRecoveredBy(operatorId);
        alert.setRecoveredByName(StringUtils.blankToDefault(operatorName, ""));
        alert.setRecoveredTime(now);
        alert.setRecoveredFlag(recovered ? "Y" : "N");
        alert.setRecoveredResult(bo.getResult().trim());
        alert.setAlertStatus(recovered ? "RECOVERED" : "HANDLING");
        alert.setLastChangeReason(bo.getResult().trim());
        appendHistory(alert, "VERIFY_RECOVERY", operatorId, operatorName, bo.getResult().trim(), now);
        alertMapper.updateById(alert);
        return alertMapper.selectVoById(alertId);
    }

    @Transactional(rollbackFor = Exception.class)
    public RiskAlertVo review(Long alertId, RiskAlertClosureBo bo, Long operatorId, String operatorName) {
        RiskAlert alert = requiredOpen(alertId);
        if (alert.getRecoveredTime() == null) {
            throw new ServiceException("告警尚未恢复复核，不能复盘");
        }
        if (bo == null || StringUtils.isBlank(bo.getConclusion())) {
            throw new ServiceException("告警复盘结论不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        alert.setReviewedBy(operatorId);
        alert.setReviewedByName(StringUtils.blankToDefault(operatorName, ""));
        alert.setReviewedTime(now);
        alert.setReviewConclusion(bo.getConclusion().trim());
        alert.setAlertStatus("CLOSED");
        alert.setClosedTime(now);
        alert.setLastChangeReason(bo.getConclusion().trim());
        appendHistory(alert, "REVIEW", operatorId, operatorName, bo.getConclusion().trim(), now);
        alertMapper.updateById(alert);
        return alertMapper.selectVoById(alertId);
    }

    public RiskAlertVo queryClosure(Long alertId) {
        RiskAlertVo vo = alertMapper.selectVoById(alertId);
        if (vo == null) {
            throw new ServiceException("风险预警不存在:" + alertId);
        }
        return vo;
    }

    private RiskAlert requiredOpen(Long alertId) {
        RiskAlert alert = alertId == null ? null : alertMapper.selectById(alertId);
        if (alert == null) {
            throw new ServiceException("风险预警不存在:" + alertId);
        }
        if ("CLOSED".equalsIgnoreCase(alert.getAlertStatus())) {
            throw new ServiceException("告警已关闭，不能继续变更闭环记录");
        }
        return alert;
    }

    private String note(RiskAlertClosureBo bo, String fallback) {
        return bo == null || StringUtils.isBlank(bo.getNote()) ? fallback : bo.getNote().trim();
    }

    private void appendHistory(RiskAlert alert, String action, Long operatorId, String operatorName,
                               String note, LocalDateTime time) {
        List<Map<String, Object>> history = new ArrayList<>();
        if (StringUtils.isNotBlank(alert.getClosureHistory())) {
            try {
                List<Map<String, Object>> existing = jsonMapper.readValue(alert.getClosureHistory(),
                    new TypeReference<>() {
                    });
                if (existing != null) {
                    history.addAll(existing);
                }
            } catch (RuntimeException ignored) {
                // 损坏的历史轨迹不应阻断闭环，可重新从本次动作记录
            }
        }
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("action", action);
        entry.put("operatorId", operatorId);
        entry.put("operatorName", StringUtils.blankToDefault(operatorName, ""));
        entry.put("time", time.toString());
        entry.put("note", note);
        entry.put("status", alert.getAlertStatus());
        history.add(entry);
        alert.setClosureHistory(jsonMapper.writeValueAsString(history));
    }
}

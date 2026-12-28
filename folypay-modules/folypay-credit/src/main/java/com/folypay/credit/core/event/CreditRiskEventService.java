package com.folypay.credit.core.event;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.credit.core.RiskResponseMapper;
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditApplyVersion;
import com.folypay.credit.domain.CreditInstallmentSupplement;
import com.folypay.credit.domain.CreditOutboxEvent;
import com.folypay.credit.domain.LoanApply;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditApplyVersionMapper;
import com.folypay.credit.mapper.CreditInstallmentSupplementMapper;
import com.folypay.credit.mapper.CreditOutboxEventMapper;
import com.folypay.credit.mapper.LoanApplyMapper;
import com.folypay.credit.service.CreditLimitAdjustService;
import com.folypay.credit.service.ICreditApplyService;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.credit.service.ILoanApplyService;
import com.folypay.credit.service.impl.InstallmentJourneyServiceImpl;
import com.folypay.credit.service.impl.VersionedCreditGrantServiceImpl;
import com.folypay.risk.api.domain.RemoteRiskDecisionEvent;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * credit 消费风险决策事件并按场景幂等回写对应业务事实与 Outbox。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CreditRiskEventService {

    private static final Set<String> ROUTING_EVENTS = Set.of(
        "DECISION_FINAL", "DECISION_ROUTE", "DECISION_FAILED", "SUPPLEMENT_REQUEST",
        "STEP_UP_REQUEST", "REVIEW_CALLBACK");

    private final CreditOutboxEventMapper outboxEventMapper;
    private final CreditApplyMapper creditApplyMapper;
    private final CreditApplyVersionMapper creditApplyVersionMapper;
    private final LoanApplyMapper loanApplyMapper;
    private final CreditInstallmentSupplementMapper supplementMapper;
    private final ICreditApplyService creditApplyService;
    private final ILoanApplyService loanApplyService;
    private final CreditLimitAdjustService creditLimitAdjustService;
    private final InstallmentJourneyServiceImpl installmentJourneyService;
    private final ICreditOutboxEventService outboxService;
    private final JsonMapper jsonMapper;

    /**
     * 校验事件载荷并路由到授信、用信、额度调整或补件重评领域回写。
     *
     * @param event 风险决策事件
     */
    public void handle(RemoteRiskDecisionEvent event) {
        validateEnvelope(event);
        if (event.getPayloadData() == null
            || !event.getPayloadHash().equalsIgnoreCase(EncryptUtils.encryptBySha256(event.getPayloadData()))) {
            throw new PermanentEventException("风险事件载荷哈希不一致: eventId=" + event.getEventId());
        }
        RemoteRiskDecisionVo payload;
        try {
            payload = jsonMapper.readValue(event.getPayloadData(), RemoteRiskDecisionVo.class);
        } catch (RuntimeException exception) {
            throw new PermanentEventException("风险事件载荷解析失败: eventId=" + event.getEventId());
        }
        if (payload == null) {
            throw new PermanentEventException("风险事件载荷为空: eventId=" + event.getEventId());
        }
        RiskResult result = RiskResponseMapper.toRiskResult(payload);
        String eventType = event.getEventType();
        if ("DECISION_FAILED".equals(eventType)) {
            result.setProcessStatus("FAIL");
            result.setRiskResult(null);
            result.setFinalFlag(false);
        }
        result.setEventId(event.getEventId());
        if (StringUtils.isBlank(result.getRequestId())) {
            result.setRequestId(event.getRequestId());
        }
        if (result.getDecisionId() == null) {
            result.setDecisionId(event.getDecisionId());
        }
        String scene = event.getSceneCode().trim().toUpperCase();
        if ("CREDIT".equals(scene)) {
            routeCredit(result);
        } else if ("LOAN".equals(scene)) {
            routeLoan(result);
        } else if (CreditLimitAdjustService.SCENE_CODE.equals(scene)) {
            routeLimitAdjust(event, result);
        } else {
            throw new PermanentEventException("不支持的风险事件场景: " + event.getSceneCode());
        }
        updateOutbox(event, result);
    }

    private void validateEnvelope(RemoteRiskDecisionEvent event) {
        if (event == null || StringUtils.isBlank(event.getEventId()) || StringUtils.isBlank(event.getEventType())
            || StringUtils.isBlank(event.getSceneCode()) || StringUtils.isBlank(event.getRequestId())
            || StringUtils.isBlank(event.getPayloadHash())) {
            throw new PermanentEventException("风险事件必要标识缺失");
        }
        if (!ROUTING_EVENTS.contains(event.getEventType())) {
            throw new PermanentEventException("不支持的风险事件类型: " + event.getEventType());
        }
    }

    private void routeCredit(RiskResult result) {
        String requestId = result.getRequestId();
        Long decisionId = result.getDecisionId();
        CreditInstallmentSupplement supplement = findSupplement(requestId, decisionId);
        if (supplement != null) {
            installmentJourneyService.applyReassessmentResult(requestId, decisionId, result);
            syncReassessmentVersion(supplement, requestId);
            creditApplyService.applyRiskResult(supplement.getApplyId(), result);
            return;
        }
        CreditApplyVersion version = findVersionByRiskRequestId(requestId);
        if (version != null) {
            creditApplyService.applyRiskResult(version.getApplyId(), result);
            return;
        }
        CreditApply apply = findApplyByApplyNo(requestId);
        if (apply != null) {
            creditApplyService.applyRiskResult(apply.getApplyId(), result);
            return;
        }
        CreditOutboxEvent outbox = findOutbox("CREDIT", requestId);
        Long applyId = outbox == null || !"CREDIT".equalsIgnoreCase(outbox.getAggregateType())
            ? null : parseLong(outbox.getAggregateId());
        if (applyId != null) {
            creditApplyService.applyRiskResult(applyId, result);
            return;
        }
        throw new ServiceException("未找到风险事件对应的授信申请: requestId=" + requestId);
    }

    private void routeLoan(RiskResult result) {
        String requestId = result.getRequestId();
        LoanApply apply = loanApplyMapper.selectList(Wrappers.<LoanApply>lambdaQuery()
            .eq(LoanApply::getApplyNo, requestId)
            .last("limit 1")).stream().findFirst().orElse(null);
        if (apply != null) {
            loanApplyService.applyRiskResult(apply.getLoanApplyId(), result);
            return;
        }
        CreditOutboxEvent outbox = findOutbox("LOAN", requestId);
        Long loanApplyId = outbox == null || !"LOAN".equalsIgnoreCase(outbox.getAggregateType())
            ? null : parseLong(outbox.getAggregateId());
        if (loanApplyId != null) {
            loanApplyService.applyRiskResult(loanApplyId, result);
            return;
        }
        throw new ServiceException("未找到风险事件对应的用信申请: requestId=" + requestId);
    }

    private void routeLimitAdjust(RemoteRiskDecisionEvent event, RiskResult result) {
        if (creditLimitAdjustService.applyRiskResult(result.getRequestId(), result) == null) {
            log.warn("未找到风险事件对应的额度调整记录, requestId={}, eventId={}",
                result.getRequestId(), event.getEventId());
        }
    }

    private CreditInstallmentSupplement findSupplement(String requestId, Long decisionId) {
        if (StringUtils.isNotBlank(requestId)) {
            CreditInstallmentSupplement byRequest = supplementMapper.selectList(
                Wrappers.<CreditInstallmentSupplement>lambdaQuery()
                    .eq(CreditInstallmentSupplement::getReassessmentRequestId, requestId)
                    .last("limit 1")).stream().findFirst().orElse(null);
            if (byRequest != null) {
                return byRequest;
            }
        }
        return decisionId == null ? null : supplementMapper.selectList(
            Wrappers.<CreditInstallmentSupplement>lambdaQuery()
                .eq(CreditInstallmentSupplement::getReassessmentDecisionId, decisionId)
                .last("limit 1")).stream().findFirst().orElse(null);
    }

    private CreditApplyVersion findVersionByRiskRequestId(String requestId) {
        if (StringUtils.isBlank(requestId)) {
            return null;
        }
        return creditApplyVersionMapper.selectList(Wrappers.<CreditApplyVersion>lambdaQuery()
            .eq(CreditApplyVersion::getRiskRequestId, requestId)
            .orderByDesc(CreditApplyVersion::getVersionNo)
            .last("limit 1")).stream().findFirst().orElse(null);
    }

    private CreditApply findApplyByApplyNo(String applyNo) {
        if (StringUtils.isBlank(applyNo)) {
            return null;
        }
        return creditApplyMapper.selectList(Wrappers.<CreditApply>lambdaQuery()
            .eq(CreditApply::getApplyNo, applyNo)
            .last("limit 1")).stream().findFirst().orElse(null);
    }

    private void syncReassessmentVersion(CreditInstallmentSupplement supplement, String reassessmentRequestId) {
        if (supplement.getApplyId() == null || StringUtils.isBlank(reassessmentRequestId)) {
            return;
        }
        CreditApplyVersion version = creditApplyVersionMapper.selectLatestByApplyId(supplement.getApplyId());
        if (version == null || !VersionedCreditGrantServiceImpl.FROZEN.equals(version.getStatus())
            || !Objects.equals(version.getRiskDecisionId(), supplement.getRiskDecisionId())
            || reassessmentRequestId.equals(version.getRiskRequestId())) {
            return;
        }
        version.setRiskRequestId(reassessmentRequestId);
        creditApplyVersionMapper.updateById(version);
    }

    private void updateOutbox(RemoteRiskDecisionEvent event, RiskResult result) {
        CreditOutboxEvent outbox = findOutbox(event.getSceneCode(), event.getRequestId());
        if (outbox == null || "SUCCESS".equals(outbox.getPublishStatus())) {
            return;
        }
        if ("FAIL".equals(result.getProcessStatus())) {
            outboxService.markRetry(outbox.getOutboxId(), failureMessage(result));
            return;
        }
        outboxService.saveDecision(outbox.getOutboxId(), result);
        outboxService.markCompleted(outbox.getOutboxId());
    }

    private CreditOutboxEvent findOutbox(String sceneCode, String requestId) {
        if (StringUtils.isBlank(requestId)) {
            return null;
        }
        return outboxEventMapper.selectList(Wrappers.<CreditOutboxEvent>lambdaQuery()
            .eq(CreditOutboxEvent::getSceneCode, sceneCode)
            .eq(CreditOutboxEvent::getRequestId, requestId)
            .orderByDesc(CreditOutboxEvent::getOutboxId)
            .last("limit 1")).stream().findFirst().orElse(null);
    }

    private String failureMessage(RiskResult result) {
        Map<String, Object> extensions = result.getExtensions();
        Object message = extensions == null ? null : extensions.get("errorMessage");
        if (message != null && !message.toString().isBlank()) {
            return message.toString();
        }
        if (result.getReasons() != null && !result.getReasons().isEmpty()) {
            return String.join(",", result.getReasons());
        }
        return "风险决策技术处理失败";
    }

    private Long parseLong(String value) {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        try {
            return Long.valueOf(value.trim());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    /**
     * 事件本身不可恢复错误（载荷损坏、哈希不一致、必要标识缺失），消费端直接转入死信。
     */
    public static class PermanentEventException extends RuntimeException {

        public PermanentEventException(String message) {
            super(message);
        }
    }
}

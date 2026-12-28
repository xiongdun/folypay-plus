package com.folypay.credit.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.credit.core.RiskDecisionRequestFactory;
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.core.RiskService;
import com.folypay.credit.domain.CreditContract;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.CreditRiskAction;
import com.folypay.credit.domain.bo.CreditLimitAdjustBo;
import com.folypay.credit.domain.vo.CreditLimitAdjustVo;
import com.folypay.credit.domain.vo.CreditLineVo;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.mapper.CreditRiskActionMapper;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskDisposition;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 额度调整风险决策执行器：以原请求号幂等发起 LIMIT_ADJUST 决策，
 * 仅按最终通过结果调整额度并记录额度流水与审计；技术失败不调整额度且可按原请求恢复。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
@RequiredArgsConstructor
@Service
public class CreditLimitAdjustService {

    public static final String SCENE_CODE = "LIMIT_ADJUST";
    public static final String ACTION_TYPE = "LIMIT_ADJUST";

    private static final String STATUS_PROCESSING = "PROCESSING";
    private static final String STATUS_SUCCESS = "SUCCESS";
    private static final String STATUS_REJECTED = "REJECTED";
    private static final String STATUS_FAILED = "FAILED";
    private static final String CHANGE_INCREASE = "INCREASE";
    private static final String CHANGE_DECREASE = "DECREASE";
    private static final String CHANGE_NONE = "NONE";

    private final CreditRiskActionMapper actionMapper;
    private final CreditContractMapper contractMapper;
    private final CreditLineMapper lineMapper;
    private final ICreditLineService lineService;
    private final RiskService riskService;
    private final IBizStatusLogService bizStatusLogService;
    private final JsonMapper jsonMapper;

    /**
     * 发起或恢复一次额度调整决策；同一 requestId 的重复请求返回首次结果。
     *
     * @param bo       额度调整参数
     * @param operator 操作者或触发来源
     * @return 额度调整回执
     */
    public CreditLimitAdjustVo adjust(CreditLimitAdjustBo bo, String operator) {
        ValidatedCommand command = validate(bo);
        String payload = commandPayload(command);
        String requestHash = EncryptUtils.encryptBySha256(payload);
        CreditRiskAction action = actionMapper.selectByRequestId(command.requestId);
        boolean replayAttempt = action != null;
        if (action != null) {
            CreditLimitAdjustVo conflict = conflictIfReused(action, command, requestHash);
            if (conflict != null) {
                return conflict;
            }
            if (isTerminal(action.getActionStatus())) {
                return replay(action);
            }
        }
        CreditLine line = lineOf(command);
        CreditContract contract = contractOf(line);
        validateOwnership(command, line, contract);
        if (action == null) {
            action = newAction(command, payload, requestHash, line);
            try {
                if (actionMapper.insert(action) <= 0) {
                    throw new ServiceException("额度调整审计记录保存失败");
                }
            } catch (DuplicateKeyException exception) {
                CreditRiskAction concurrent = actionMapper.selectByRequestId(command.requestId);
                if (concurrent == null) {
                    throw new ServiceException("同一额度调整请求正在处理，请使用原请求号查询/重试");
                }
                CreditLimitAdjustVo conflict = conflictIfReused(concurrent, command, requestHash);
                if (conflict != null) {
                    return conflict;
                }
                if (isTerminal(concurrent.getActionStatus())) {
                    return replay(concurrent);
                }
                action = concurrent;
                replayAttempt = true;
            }
        }
        if (action.getPreviousAmount() == null) {
            action.setPreviousAmount(line.getTotalAmount());
        }
        String operatorName = StringUtils.isBlank(operator) ? "system" : operator.trim();
        CreditLine policyLine = refreshedLine(line.getLineId(), line);
        BigDecimal usedNow = policyLine.getUsedAmount() == null ? BigDecimal.ZERO : policyLine.getUsedAmount();
        if (command.targetAmount.compareTo(usedNow) < 0) {
            return finishRejected(action, policyLine, contract, command, null, null,
                "目标额度 " + command.targetAmount.toPlainString() + " 低于当前已用额度 "
                    + usedNow.toPlainString() + "，不允许直接下调",
                operatorName, replayAttempt);
        }

        RiskResult result = null;
        try {
            if (replayAttempt) {
                result = riskService.getDecision(SCENE_CODE, command.requestId);
            }
            if (result == null) {
                RemoteRiskDecisionBo request = RiskDecisionRequestFactory.limitAdjustSnapshot(contract, line,
                    command.targetAmount, command.reason, command.requestId, command.source);
                result = riskService.evaluate(request);
            }
        } catch (RuntimeException exception) {
            return finishFailure(action, line, contract, command, result, null,
                "风控决策调用失败:" + errorMessage(exception), operatorName, replayAttempt);
        }
        return handleResult(action, line, contract, command, result, operatorName, replayAttempt);
    }

    /**
     * 按原请求号查询额度调整回执，不触发重评或额度变更。
     *
     * @param requestId 额度调整请求号
     * @return 已保存的回执，不存在时返回 null
     */
    public CreditLimitAdjustVo query(String requestId) {
        if (StringUtils.isBlank(requestId)) {
            return null;
        }
        CreditRiskAction action = actionMapper.selectByRequestId(requestId.trim());
        if (action == null || !ACTION_TYPE.equals(action.getActionType())
            || StringUtils.isBlank(action.getResponsePayload())) {
            return null;
        }
        return parseResponse(action.getResponsePayload());
    }

    /**
     * 按原请求号幂等回写异步风险结果或对账结果，仅首次终态更新额度并记录流水。
     *
     * @param requestId 额度调整请求号
     * @param result    风险决策结果
     * @return 最新额度调整回执，不存在对应审计记录时返回 null
     */
    public CreditLimitAdjustVo applyRiskResult(String requestId, RiskResult result) {
        if (StringUtils.isBlank(requestId)) {
            return null;
        }
        CreditRiskAction action = actionMapper.selectByRequestId(requestId.trim());
        if (action == null || !ACTION_TYPE.equals(action.getActionType())) {
            return null;
        }
        if (isTerminal(action.getActionStatus())) {
            return replay(action);
        }
        ValidatedCommand command = commandOf(action);
        CreditLine line = lineOf(command);
        CreditContract contract = contractOf(line);
        validateOwnership(command, line, contract);
        String operator = StringUtils.isBlank(command.source) ? "system" : command.source.trim();
        return handleResult(action, line, contract, command, result, operator, true);
    }

    private ValidatedCommand commandOf(CreditRiskAction action) {
        if (StringUtils.isBlank(action.getRequestPayload())) {
            throw new ServiceException("额度调整审计记录缺少请求快照");
        }
        try {
            JsonNode payload = jsonMapper.readTree(action.getRequestPayload());
            return new ValidatedCommand(
                textOf(payload, "requestId"),
                longOf(payload, "lineId"),
                longOf(payload, "creditContractId"),
                longOf(payload, "customerId"),
                decimalOf(payload, "targetAmount"),
                textOf(payload, "reason"),
                textOf(payload, "source"));
        } catch (RuntimeException exception) {
            throw new ServiceException("额度调整请求快照解析失败");
        }
    }

    private String textOf(JsonNode payload, String field) {
        JsonNode node = payload.get(field);
        return node == null || node.isNull() ? null : node.asText();
    }

    private Long longOf(JsonNode payload, String field) {
        JsonNode node = payload.get(field);
        return node == null || node.isNull() || !node.isNumber() ? null : node.asLong();
    }

    private BigDecimal decimalOf(JsonNode payload, String field) {
        String text = textOf(payload, field);
        if (StringUtils.isBlank(text)) {
            return null;
        }
        try {
            return new BigDecimal(text);
        } catch (NumberFormatException exception) {
            throw new ServiceException("额度调整请求快照金额非法");
        }
    }

    private CreditLimitAdjustVo handleResult(CreditRiskAction action, CreditLine line, CreditContract contract,
                                             ValidatedCommand command, RiskResult result, String operator,
                                             boolean replayAttempt) {
        if (result == null) {
            return finishFailure(action, line, contract, command, null, null,
                "风控服务未返回决策结果", operator, replayAttempt);
        }
        String processStatus = result.getProcessStatus();
        String riskResult = result.getRiskResult();
        if ("FAIL".equalsIgnoreCase(processStatus) || "FAIL".equalsIgnoreCase(riskResult)) {
            return finishFailure(action, line, contract, command, result, null,
                reasonsText(result, "风险技术处理失败"), operator, replayAttempt);
        }
        boolean finalDecision = Boolean.TRUE.equals(result.getFinalFlag());
        boolean successProcess = processStatus == null || "SUCCESS".equalsIgnoreCase(processStatus);
        boolean pass = "PASS".equalsIgnoreCase(riskResult);
        boolean reject = "REJECT".equalsIgnoreCase(riskResult)
            || result.dispositionCodes().contains("REJECT");
        if (!finalDecision || !successProcess || !(pass || reject)) {
            String pendingReason = !finalDecision || !successProcess
                ? "风险决策尚未最终完成:" + StringUtils.blankToDefault(processStatus, StringUtils.blankToDefault(riskResult, "PROCESSING"))
                : "风险决策待人工处理:" + StringUtils.blankToDefault(riskResult, "MANUAL");
            return finishProcessing(action, line, contract, command, result, pendingReason, operator, replayAttempt);
        }
        if (reject) {
            return finishRejected(action, line, contract, command, result, null,
                reasonsText(result, "风险决策拒绝额度调整"), operator, replayAttempt);
        }
        BigDecimal suggested = resolveSuggestedAmount(result, command.targetAmount);
        if (suggested == null || suggested.compareTo(BigDecimal.ZERO) < 0) {
            return finishRejected(action, line, contract, command, result, null,
                "风险建议额度非法", operator, replayAttempt);
        }
        CreditLine current = refreshedLine(line.getLineId(), line);
        BigDecimal used = current.getUsedAmount() == null ? BigDecimal.ZERO : current.getUsedAmount();
        BigDecimal currentTotal = current.getTotalAmount() == null ? BigDecimal.ZERO : current.getTotalAmount();
        if (suggested.compareTo(used) < 0) {
            return finishRejected(action, current, contract, command, result, suggested,
                "目标额度 " + suggested.toPlainString() + " 低于当前已用额度 " + used.toPlainString()
                    + "，不允许直接下调", operator, replayAttempt);
        }
        BigDecimal previous = action.getPreviousAmount() == null ? currentTotal : action.getPreviousAmount();
        if (currentTotal.compareTo(suggested) != 0) {
            try {
                lineService.adjustTotal(current.getLineId(), suggested, command.reason, ACTION_TYPE, command.requestId);
            } catch (RuntimeException exception) {
                String message = errorMessage(exception);
                if (message != null && message.contains("低于已用额度")) {
                    return finishRejected(action, current, contract, command, result, suggested,
                        message, operator, replayAttempt);
                }
                return finishFailure(action, current, contract, command, result, suggested,
                    "额度调整失败:" + message, operator, replayAttempt);
            }
            current = refreshedLine(current.getLineId(), current);
            current.setUsedAmount(used);
            current.setTotalAmount(suggested);
            current.setAvailableAmount(suggested.subtract(used));
        }
        BigDecimal actualAfter = current.getTotalAmount() == null ? suggested : current.getTotalAmount();
        String changeType = changeType(previous, actualAfter);
        return finishSuccess(action, current, contract, command, result, suggested, previous, actualAfter,
            changeType, operator, replayAttempt);
    }

    private CreditLimitAdjustVo finishSuccess(CreditRiskAction action, CreditLine line, CreditContract contract,
                                              ValidatedCommand command, RiskResult result, BigDecimal suggested,
                                              BigDecimal previous, BigDecimal actualAfter, String changeType,
                                              String operator, boolean replayAttempt) {
        CreditLimitAdjustVo vo = baseResponse(action, contract, line, command, replayAttempt);
        vo.setStatus(STATUS_SUCCESS);
        vo.setRetryable(false);
        vo.setDecisionId(result.getDecisionId());
        vo.setRiskResult(result.getRiskResult());
        vo.setRiskGrade(result.effectiveRiskGrade());
        vo.setDispositionCode(result.primaryDispositionCode());
        vo.setRiskSuggestedAmount(suggested);
        vo.setPreviousAmount(previous);
        vo.setAdjustedAmount(actualAfter);
        vo.setLineChangeType(changeType);
        vo.setFinishedTime(LocalDateTime.now());
        persist(action, vo, result, previous, actualAfter, changeType, null, operator, contract);
        return vo;
    }

    private CreditLimitAdjustVo finishRejected(CreditRiskAction action, CreditLine line, CreditContract contract,
                                               ValidatedCommand command, RiskResult result, BigDecimal suggested,
                                               String reason, String operator, boolean replayAttempt) {
        CreditLine current = refreshedLine(line.getLineId(), line);
        BigDecimal previous = action.getPreviousAmount() == null
            ? current.getTotalAmount() : action.getPreviousAmount();
        BigDecimal actual = current.getTotalAmount() == null ? previous : current.getTotalAmount();
        CreditLimitAdjustVo vo = baseResponse(action, contract, current, command, replayAttempt);
        vo.setStatus(STATUS_REJECTED);
        vo.setRetryable(false);
        vo.setReason(reason);
        if (result != null) {
            vo.setDecisionId(result.getDecisionId());
            vo.setRiskResult(result.getRiskResult());
            vo.setRiskGrade(result.effectiveRiskGrade());
            vo.setDispositionCode(result.primaryDispositionCode());
        }
        vo.setRiskSuggestedAmount(suggested);
        vo.setPreviousAmount(previous);
        vo.setAdjustedAmount(actual);
        vo.setLineChangeType(changeType(previous, actual));
        vo.setFinishedTime(LocalDateTime.now());
        persist(action, vo, result, previous, actual, vo.getLineChangeType(), reason, operator, contract);
        return vo;
    }

    private CreditLimitAdjustVo finishProcessing(CreditRiskAction action, CreditLine line, CreditContract contract,
                                                 ValidatedCommand command, RiskResult result, String reason,
                                                 String operator, boolean replayAttempt) {
        CreditLine current = refreshedLine(line.getLineId(), line);
        BigDecimal previous = action.getPreviousAmount() == null
            ? current.getTotalAmount() : action.getPreviousAmount();
        BigDecimal actual = current.getTotalAmount() == null ? previous : current.getTotalAmount();
        CreditLimitAdjustVo vo = baseResponse(action, contract, current, command, replayAttempt);
        vo.setStatus(STATUS_PROCESSING);
        vo.setRetryable(true);
        vo.setReason(reason);
        if (result != null) {
            vo.setDecisionId(result.getDecisionId());
            vo.setRiskResult(result.getRiskResult());
            vo.setRiskGrade(result.effectiveRiskGrade());
            vo.setDispositionCode(result.primaryDispositionCode());
        }
        vo.setPreviousAmount(previous);
        vo.setAdjustedAmount(actual);
        vo.setLineChangeType(CHANGE_NONE);
        persist(action, vo, result, previous, actual, CHANGE_NONE, reason, operator, contract);
        return vo;
    }

    private CreditLimitAdjustVo finishFailure(CreditRiskAction action, CreditLine line, CreditContract contract,
                                              ValidatedCommand command, RiskResult result, BigDecimal suggested,
                                              String reason, String operator, boolean replayAttempt) {
        CreditLine current = refreshedLine(line.getLineId(), line);
        BigDecimal previous = action.getPreviousAmount() == null
            ? current.getTotalAmount() : action.getPreviousAmount();
        BigDecimal actual = current.getTotalAmount() == null ? previous : current.getTotalAmount();
        CreditLimitAdjustVo vo = baseResponse(action, contract, current, command, replayAttempt);
        vo.setStatus(STATUS_FAILED);
        vo.setRetryable(true);
        vo.setReason(reason);
        if (result != null) {
            vo.setDecisionId(result.getDecisionId());
            vo.setRiskResult(result.getRiskResult());
            vo.setRiskGrade(result.effectiveRiskGrade());
            vo.setDispositionCode(result.primaryDispositionCode());
        }
        vo.setRiskSuggestedAmount(suggested);
        vo.setPreviousAmount(previous);
        vo.setAdjustedAmount(actual);
        vo.setLineChangeType(CHANGE_NONE);
        vo.setFinishedTime(LocalDateTime.now());
        persist(action, vo, result, previous, actual, CHANGE_NONE, reason, operator, contract);
        return vo;
    }

    private void persist(CreditRiskAction action, CreditLimitAdjustVo vo, RiskResult result,
                         BigDecimal previous, BigDecimal adjusted, String changeType, String rejectReason,
                         String operator, CreditContract contract) {
        String previousStatus = StringUtils.blankToDefault(action.getActionStatus(), STATUS_PROCESSING);
        action.setActionStatus(vo.getStatus());
        action.setDecisionId(vo.getDecisionId());
        action.setPreviousAmount(previous);
        action.setAdjustedAmount(adjusted);
        action.setLineChangeType(changeType);
        action.setRejectReason(rejectReason);
        action.setStructuredResult(jsonMapper.writeValueAsString(structured(action, vo, result)));
        action.setResponsePayload(jsonMapper.writeValueAsString(vo));
        action.setUpdateTime(LocalDateTime.now());
        if (actionMapper.updateById(action) <= 0) {
            throw new ServiceException("额度调整审计记录更新失败");
        }
        bizStatusLogService.recordTransition("CREDIT_LINE", vo.getLineId(), contract.getContractNo(),
            previousStatus, vo.getStatus(), vo.getLineStatus(), vo.getLineStatus(), ACTION_TYPE,
            operator, vo.getDecisionId(), vo.getActionRequestId());
    }

    private Map<String, Object> structured(CreditRiskAction action, CreditLimitAdjustVo vo, RiskResult result) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("actionRequestId", vo.getActionRequestId());
        value.put("status", vo.getStatus());
        value.put("reason", vo.getReason());
        value.put("decisionId", vo.getDecisionId());
        value.put("riskResult", vo.getRiskResult());
        value.put("riskGrade", vo.getRiskGrade());
        value.put("dispositionCode", vo.getDispositionCode());
        value.put("requestedAmount", vo.getRequestedAmount());
        value.put("riskSuggestedAmount", vo.getRiskSuggestedAmount());
        value.put("previousAmount", vo.getPreviousAmount());
        value.put("adjustedAmount", vo.getAdjustedAmount());
        value.put("lineChangeType", vo.getLineChangeType());
        value.put("usedAmount", vo.getUsedAmount());
        value.put("availableAmount", vo.getAvailableAmount());
        value.put("lineStatus", vo.getLineStatus());
        value.put("finishedTime", vo.getFinishedTime());
        if (result != null) {
            value.put("processStatus", result.getProcessStatus());
            value.put("finalFlag", result.getFinalFlag());
            value.put("reasons", result.getReasons() == null ? List.of() : new ArrayList<>(result.getReasons()));
            value.put("dispositionCodes", result.dispositionCodes());
        }
        value.put("auditActionId", action.getCreditActionId());
        return value;
    }

    private CreditLimitAdjustVo baseResponse(CreditRiskAction action, CreditContract contract, CreditLine line,
                                             ValidatedCommand command, boolean replayAttempt) {
        CreditLimitAdjustVo vo = new CreditLimitAdjustVo();
        vo.setActionRequestId(command.requestId);
        vo.setActionType(ACTION_TYPE);
        vo.setIdempotentReplay(replayAttempt);
        vo.setLineId(line.getLineId());
        vo.setCreditContractId(contract.getContractId());
        vo.setCustomerId(contract.getCustomerId());
        vo.setContractNo(contract.getContractNo());
        vo.setRequestedAmount(command.targetAmount);
        vo.setUsedAmount(line.getUsedAmount());
        vo.setAvailableAmount(line.getAvailableAmount());
        vo.setFrozenAmount(line.getFrozenAmount());
        vo.setLineStatus(line.getBizStatus());
        vo.setPreviousAmount(line.getTotalAmount());
        vo.setAdjustedAmount(line.getTotalAmount());
        vo.setLineChangeType(CHANGE_NONE);
        return vo;
    }

    private CreditLimitAdjustVo conflictIfReused(CreditRiskAction existing, ValidatedCommand command,
                                                 String requestHash) {
        String reason = null;
        if (!ACTION_TYPE.equals(existing.getActionType())) {
            reason = "同一requestId已被其他动作类型使用";
        } else if (existing.getRequestHash() != null && !existing.getRequestHash().equals(requestHash)) {
            reason = "同一requestId的额度调整请求内容不一致";
        }
        if (reason == null) {
            return null;
        }
        CreditLimitAdjustVo vo = new CreditLimitAdjustVo();
        vo.setActionRequestId(command.requestId);
        vo.setActionType(ACTION_TYPE);
        vo.setStatus(STATUS_REJECTED);
        vo.setIdempotentReplay(false);
        vo.setRetryable(false);
        vo.setReason(reason);
        vo.setLineId(command.lineId);
        vo.setCreditContractId(command.creditContractId);
        vo.setCustomerId(command.customerId);
        vo.setRequestedAmount(command.targetAmount);
        vo.setFinishedTime(LocalDateTime.now());
        return vo;
    }

    private CreditLimitAdjustVo replay(CreditRiskAction action) {
        if (StringUtils.isBlank(action.getResponsePayload())) {
            throw new ServiceException("原额度调整回执不存在，无法重放，请联系运营核对审计记录");
        }
        CreditLimitAdjustVo vo = parseResponse(action.getResponsePayload());
        vo.setIdempotentReplay(true);
        return vo;
    }

    private CreditLimitAdjustVo parseResponse(String payload) {
        try {
            return jsonMapper.readValue(payload, CreditLimitAdjustVo.class);
        } catch (RuntimeException exception) {
            throw new ServiceException("原额度调整回执解析失败");
        }
    }

    private CreditRiskAction newAction(ValidatedCommand command, String payload, String requestHash,
                                       CreditLine line) {
        CreditRiskAction action = new CreditRiskAction();
        LocalDateTime now = LocalDateTime.now();
        action.setCreditActionId(IdWorker.getId());
        action.setActionRequestId(command.requestId);
        action.setActionType(ACTION_TYPE);
        action.setRequestPayload(payload);
        action.setRequestHash(requestHash);
        action.setReceiptNo("CR" + IdWorker.getId());
        action.setActionStatus(STATUS_PROCESSING);
        action.setPreviousAmount(line.getTotalAmount());
        action.setAdjustedAmount(line.getTotalAmount());
        action.setLineChangeType(CHANGE_NONE);
        action.setCreateTime(now);
        action.setUpdateTime(now);
        action.setDelFlag("0");
        return action;
    }

    private CreditLine lineOf(ValidatedCommand command) {
        CreditLine line = null;
        if (command.lineId != null) {
            line = lineMapper.selectById(command.lineId);
        } else if (command.creditContractId != null) {
            CreditLineVo lineVo = lineService.selectLineByContractId(command.creditContractId);
            if (lineVo != null) {
                line = lineMapper.selectById(lineVo.getLineId());
            }
        }
        if (line == null) {
            throw new ServiceException("额度账户不存在");
        }
        return line;
    }

    private CreditContract contractOf(CreditLine line) {
        CreditContract contract = line.getCreditContractId() == null ? null
            : contractMapper.selectById(line.getCreditContractId());
        if (contract == null) {
            throw new ServiceException("授信合同不存在");
        }
        return contract;
    }

    private void validateOwnership(ValidatedCommand command, CreditLine line, CreditContract contract) {
        if (!Objects.equals(contract.getContractId(), line.getCreditContractId())
            || !Objects.equals(contract.getCustomerId(), line.getCustomerId())) {
            throw new ServiceException("额度调整上下文不一致:授信合同与额度账户归属不匹配");
        }
        if (command.customerId != null && !Objects.equals(command.customerId, line.getCustomerId())) {
            throw new ServiceException("额度调整客户与额度账户归属不一致");
        }
        if (command.creditContractId != null
            && !Objects.equals(command.creditContractId, line.getCreditContractId())) {
            throw new ServiceException("额度调整授信合同与额度账户归属不一致");
        }
    }

    private CreditLine refreshedLine(Long lineId, CreditLine fallback) {
        CreditLine current = lineId == null ? null : lineMapper.selectById(lineId);
        return current == null ? fallback : current;
    }

    private ValidatedCommand validate(CreditLimitAdjustBo bo) {
        if (bo == null) {
            throw new ServiceException("额度调整请求不能为空");
        }
        if (StringUtils.isBlank(bo.getRequestId())) {
            throw new ServiceException("requestId不能为空");
        }
        String requestId = bo.getRequestId().trim();
        if (requestId.length() > 128) {
            throw new ServiceException("requestId不能超过128字符");
        }
        if (bo.getLineId() == null && bo.getCreditContractId() == null) {
            throw new ServiceException("额度调整必须提供额度账户ID或授信合同ID");
        }
        if (bo.getTargetAmount() == null || bo.getTargetAmount().compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("额度调整目标额度不能为空且不能小于零");
        }
        if (StringUtils.isBlank(bo.getReason())) {
            throw new ServiceException("额度调整原因不能为空");
        }
        String reason = bo.getReason().trim();
        if (reason.length() > 500) {
            throw new ServiceException("额度调整原因不能超过500字符");
        }
        String source = StringUtils.isBlank(bo.getSource()) ? "SYSTEM" : bo.getSource().trim();
        if (source.length() > 64) {
            throw new ServiceException("触发来源不能超过64字符");
        }
        return new ValidatedCommand(requestId, bo.getLineId(), bo.getCreditContractId(), bo.getCustomerId(),
            bo.getTargetAmount(), reason, source);
    }

    private String commandPayload(ValidatedCommand command) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("actionType", ACTION_TYPE);
        payload.put("requestId", command.requestId);
        payload.put("lineId", command.lineId);
        payload.put("creditContractId", command.creditContractId);
        payload.put("customerId", command.customerId);
        payload.put("targetAmount", canonicalAmount(command.targetAmount));
        payload.put("reason", command.reason);
        payload.put("source", command.source);
        return jsonMapper.writer().with(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
            .writeValueAsString(payload);
    }

    private String canonicalAmount(BigDecimal amount) {
        BigDecimal stripped = amount.stripTrailingZeros();
        return (stripped.scale() < 0 ? stripped.setScale(0) : stripped).toPlainString();
    }

    private BigDecimal resolveSuggestedAmount(RiskResult result, BigDecimal requestedTarget) {
        BigDecimal suggested = result.effectiveSuggestAmount();
        if (suggested != null) {
            return suggested;
        }
        if (result.getDispositions() == null || result.getDispositions().isEmpty()) {
            return requestedTarget;
        }
        List<RemoteRiskDisposition> dispositions = new ArrayList<>(result.getDispositions());
        dispositions.sort((left, right) -> Integer.compare(
            left == null || left.getPriority() == null ? Integer.MAX_VALUE : left.getPriority(),
            right == null || right.getPriority() == null ? Integer.MAX_VALUE : right.getPriority()));
        List<String> keys = List.of("targetAmount", "targetLimit", "adjustedAmount", "limitAmount", "amount");
        for (RemoteRiskDisposition disposition : dispositions) {
            if (disposition == null || disposition.getParameters() == null) {
                continue;
            }
            for (String key : keys) {
                BigDecimal parsed = parseAmount(disposition.getParameters().get(key));
                if (parsed != null) {
                    return parsed;
                }
            }
        }
        return requestedTarget;
    }

    private BigDecimal parseAmount(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        try {
            String text = value.toString().trim();
            return text.isEmpty() ? null : new BigDecimal(text);
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private String changeType(BigDecimal previous, BigDecimal adjusted) {
        BigDecimal before = previous == null ? BigDecimal.ZERO : previous;
        BigDecimal after = adjusted == null ? before : adjusted;
        int comparison = after.compareTo(before);
        if (comparison > 0) {
            return CHANGE_INCREASE;
        }
        if (comparison < 0) {
            return CHANGE_DECREASE;
        }
        return CHANGE_NONE;
    }

    private boolean isTerminal(String status) {
        return STATUS_SUCCESS.equals(status) || STATUS_REJECTED.equals(status);
    }

    private String reasonsText(RiskResult result, String fallback) {
        if (result != null && result.getReasons() != null && !result.getReasons().isEmpty()) {
            String joined = String.join(",", result.getReasons().stream()
                .filter(item -> item != null && !item.isBlank()).toList());
            if (!joined.isBlank()) {
                return joined;
            }
        }
        if (result != null && result.primaryDisposition() != null
            && StringUtils.isNotBlank(result.primaryDisposition().getReasonCode())) {
            return result.primaryDisposition().getReasonCode();
        }
        return fallback;
    }

    private String errorMessage(RuntimeException exception) {
        String message = exception.getMessage();
        if (StringUtils.isBlank(message)) {
            message = exception.getClass().getSimpleName();
        }
        return message.length() > 500 ? message.substring(0, 500) : message;
    }

    private record ValidatedCommand(String requestId, Long lineId, Long creditContractId, Long customerId,
                                    BigDecimal targetAmount, String reason, String source) {
    }
}

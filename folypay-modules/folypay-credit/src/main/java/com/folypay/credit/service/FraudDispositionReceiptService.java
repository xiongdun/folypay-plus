package com.folypay.credit.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.credit.api.domain.RemoteCreditActionVo;
import com.folypay.credit.domain.CreditRiskAction;
import com.folypay.credit.mapper.CreditRiskActionMapper;
import com.folypay.risk.api.domain.RemoteRiskDisposition;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 授信阶段欺诈分层处置回执记录器：以申请、决策与处置编码生成稳定请求号，
 * 成功回执幂等重放不覆盖，失败或拒绝回执可由原请求号重试恢复后更新。
 */
@Service
@RequiredArgsConstructor
public class FraudDispositionReceiptService {

    public static final String REQUEST_PREFIX = "FDP-";
    public static final String STATUS_PROCESSING = "PROCESSING";
    public static final String STATUS_SUCCESS = "SUCCESS";
    public static final String STATUS_FAILED = "FAILED";
    public static final String STATUS_REJECTED = "REJECTED";

    private final CreditRiskActionMapper actionMapper;
    private final JsonMapper jsonMapper;

    /** 记录处置执行回执，同一主体决策处置的成功回执不可被覆盖。 */
    public CreditRiskAction record(ReceiptCommand command) {
        if (command == null || command.getApplyId() == null || command.getDecisionId() == null
            || command.getDisposition() == null || StringUtils.isBlank(command.getDisposition().getCode())) {
            return null;
        }
        if (actionMapper == null) {
            return null;
        }
        String requestId = requestId(command);
        String payload = payload(command);
        String requestHash = EncryptUtils.encryptBySha256(payload);
        CreditRiskAction existing = actionMapper.selectByRequestId(requestId);
        if (existing != null && STATUS_SUCCESS.equals(existing.getActionStatus())) {
            return existing;
        }
        boolean recovery = existing != null;
        CreditRiskAction action = recovery ? existing : newAction(command, requestId);
        action.setActionType(command.getDisposition().getCode());
        action.setDecisionId(command.getDecisionId());
        action.setRequestPayload(payload);
        action.setRequestHash(requestHash);
        String status = StringUtils.blankToDefault(command.getStatus(), STATUS_PROCESSING);
        action.setActionStatus(status);
        action.setRejectReason(STATUS_SUCCESS.equals(status) ? null
            : StringUtils.substring(command.getReason(), 0, 1000));
        action.setStructuredResult(command.getStructuredResult() == null ? null
            : jsonMapper.writeValueAsString(command.getStructuredResult()));
        action.setEarliestDisburseTime(command.getEarliestDisburseTime());
        action.setPreviousAmount(command.getPreviousAmount());
        action.setAdjustedAmount(command.getAdjustedAmount());
        action.setPreviousTerm(command.getPreviousTerm());
        action.setAdjustedTerm(command.getAdjustedTerm());
        action.setPreviousRate(command.getPreviousRate());
        action.setAdjustedRate(command.getAdjustedRate());
        action.setLineChangeType(StringUtils.blankToDefault(command.getLineChangeType(),
            command.getDisposition().getCode()));
        RemoteCreditActionVo receipt = receipt(action, command, status);
        action.setResponsePayload(jsonMapper.writeValueAsString(receipt));
        if (recovery) {
            actionMapper.updateById(action);
        } else {
            actionMapper.insert(action);
        }
        return action;
    }

    /** 按处置请求号查询回执。 */
    public CreditRiskAction query(String actionRequestId) {
        if (StringUtils.isBlank(actionRequestId) || actionMapper == null) {
            return null;
        }
        return actionMapper.selectByRequestId(actionRequestId);
    }

    /** 按命令计算稳定处置请求号。 */
    public String requestId(ReceiptCommand command) {
        RemoteRiskDisposition disposition = command.getDisposition();
        return requestId(command.getDecisionId(), command.getApplyId(), disposition.getCode(),
            disposition.getPriority());
    }

    /** 按决策、申请、处置编码与优先级生成定长幂等请求号，避免超出表字段长度。 */
    public String requestId(Long decisionId, Long applyId, String code, Integer priority) {
        String key = decisionId + "|" + applyId + "|" + code + "|" + (priority == null ? 0 : priority);
        return REQUEST_PREFIX + EncryptUtils.encryptBySha256(key).substring(0, 48);
    }

    private CreditRiskAction newAction(ReceiptCommand command, String requestId) {
        CreditRiskAction action = new CreditRiskAction();
        action.setCreditActionId(IdWorker.getId());
        action.setActionRequestId(requestId);
        action.setReceiptNo("CR" + IdWorker.getId());
        action.setAlertId(null);
        action.setLineChangeType(command.getDisposition().getCode());
        return action;
    }

    private String payload(ReceiptCommand command) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("applyId", command.getApplyId());
        root.put("applyNo", command.getApplyNo());
        root.put("decisionId", command.getDecisionId());
        root.put("riskResult", command.getRiskResult());
        root.put("finalFlag", command.getFinalFlag());
        root.put("disposition", command.getDisposition());
        return jsonMapper.writer().with(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
            .writeValueAsString(root);
    }

    private RemoteCreditActionVo receipt(CreditRiskAction action, ReceiptCommand command, String status) {
        RemoteCreditActionVo vo = new RemoteCreditActionVo();
        vo.setActionRequestId(action.getActionRequestId());
        vo.setReceiptNo(action.getReceiptNo());
        vo.setActionType(action.getActionType());
        vo.setStatus(status);
        vo.setReason(command.getReason());
        vo.setRiskDecisionId(command.getDecisionId());
        vo.setRiskResult(command.getRiskResult());
        vo.setRequestHash(action.getRequestHash());
        vo.setPreviousAmount(command.getPreviousAmount());
        vo.setAdjustedAmount(command.getAdjustedAmount());
        vo.setPreviousTerm(command.getPreviousTerm());
        vo.setAdjustedTerm(command.getAdjustedTerm());
        vo.setPreviousRate(command.getPreviousRate());
        vo.setAdjustedRate(command.getAdjustedRate());
        vo.setLineChangeType(action.getLineChangeType());
        vo.setEarliestDisburseTime(command.getEarliestDisburseTime());
        if (command.getVerificationOrderIds() != null) {
            vo.setVerificationOrderIds(new ArrayList<>(command.getVerificationOrderIds()));
        }
        if (command.getRequiredVerifications() != null) {
            vo.setRequiredVerifications(new ArrayList<>(command.getRequiredVerifications()));
        }
        vo.setRemainingAttempts(command.getRemainingAttempts());
        vo.setVerificationExpireTime(command.getVerificationExpireTime());
        if (command.getStructuredResult() != null) {
            vo.setStructuredResult(jsonMapper.writeValueAsString(command.getStructuredResult()));
        }
        if (!STATUS_PROCESSING.equals(status)) {
            vo.setFinishedTime(LocalDateTime.now());
        } else {
            vo.setFinishedTime(command.getFinishedTime());
        }
        return vo;
    }

    /** 处置执行回执命令。 */
    @Data
    public static class ReceiptCommand {
        private Long applyId;
        private String applyNo;
        private Long decisionId;
        private String riskResult;
        private Boolean finalFlag;
        private RemoteRiskDisposition disposition;
        private String status;
        private String reason;
        private String lineChangeType;
        private Map<String, Object> structuredResult;
        private BigDecimal previousAmount;
        private BigDecimal adjustedAmount;
        private Integer previousTerm;
        private Integer adjustedTerm;
        private BigDecimal previousRate;
        private BigDecimal adjustedRate;
        private LocalDateTime earliestDisburseTime;
        private LocalDateTime finishedTime;
        private List<Long> verificationOrderIds;
        private List<String> requiredVerifications;
        private Integer remainingAttempts;
        private LocalDateTime verificationExpireTime;
    }
}

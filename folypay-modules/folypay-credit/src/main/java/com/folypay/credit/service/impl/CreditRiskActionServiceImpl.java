package com.folypay.credit.service.impl;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.credit.api.domain.RemoteCreditActionBo;
import com.folypay.credit.api.domain.RemoteCreditActionVo;
import com.folypay.credit.domain.CreditRiskAction;
import com.folypay.credit.domain.bo.CollectionRecordBo;
import com.folypay.credit.domain.vo.CreditLineVo;
import com.folypay.credit.mapper.CreditRiskActionMapper;
import com.folypay.credit.service.CreditRiskStepUpService;
import com.folypay.credit.service.IBizStatusLogService;
import com.folypay.credit.service.ICollectionRecordService;
import com.folypay.credit.service.ICreditLineService;
import com.folypay.credit.service.ICreditRiskActionService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Set;

/** credit 风险处置执行器，请求、业务副作用和回执处于同一本地事务。 */
@Service
@RequiredArgsConstructor
public class CreditRiskActionServiceImpl implements ICreditRiskActionService {

    private static final Set<String> ACTION_TYPES = Set.of(
        "FREEZE", "UNFREEZE", "INCREASE_LIMIT", "REDUCE_LIMIT", "COLLECTION", "STEP_UP", "OBSERVE", "MANUAL_CHECK");

    private final CreditRiskActionMapper actionMapper;
    private final ICreditLineService lineService;
    private final ICollectionRecordService collectionRecordService;
    private final JsonMapper jsonMapper;
    private final IBizStatusLogService bizStatusLogService;

    @Autowired(required = false)
    private CreditRiskStepUpService stepUpService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RemoteCreditActionVo execute(RemoteCreditActionBo command) {
        validate(command);
        String payload = jsonMapper.writer().with(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
            .writeValueAsString(command);
        String requestHash = EncryptUtils.encryptBySha256(payload);
        CreditRiskAction existing = byRequestId(command.getActionRequestId());
        if (existing != null) {
            if (!existing.getRequestHash().equals(requestHash)) {
                return rejected(command, existing.getReceiptNo(), "同一actionRequestId的命令内容不一致", requestHash);
            }
            return jsonMapper.readValue(existing.getResponsePayload(), RemoteCreditActionVo.class);
        }
        CreditRiskAction action = new CreditRiskAction();
        action.setCreditActionId(IdWorker.getId());
        action.setActionRequestId(command.getActionRequestId());
        action.setActionType(command.getActionType());
        action.setAlertId(command.getAlertId());
        action.setDecisionId(command.getDecisionId());
        action.setRequestPayload(payload);
        action.setRequestHash(requestHash);
        action.setReceiptNo("CR" + IdWorker.getId());
        action.setActionStatus("PROCESSING");
        actionMapper.insert(action);
        RemoteCreditActionVo receipt;
        try {
            receipt = perform(command);
        } catch (ServiceException exception) {
            receipt = rejected(command, action.getReceiptNo(), exception.getMessage(), requestHash);
        }
        receipt.setReceiptNo(action.getReceiptNo());
        receipt.setRequestHash(requestHash);
        if (receipt.getFinishedTime() == null && !"PROCESSING".equals(receipt.getStatus())) {
            receipt.setFinishedTime(LocalDateTime.now());
        }
        action.setActionStatus(receipt.getStatus());
        action.setRejectReason(receipt.getReason());
        action.setResponsePayload(jsonMapper.writeValueAsString(receipt));
        actionMapper.updateById(action);
        bizStatusLogService.recordTransition("POSTLOAN_ACTION", action.getCreditActionId(), action.getActionRequestId(),
            "PROCESSING", action.getActionStatus(), "PROCESSING", action.getActionStatus(),
            command.getActionType(), "risk-system", null, command.getActionRequestId());
        return receipt;
    }

    @Override
    public RemoteCreditActionVo query(String actionRequestId) {
        if (StringUtils.isBlank(actionRequestId)) {
            return null;
        }
        CreditRiskAction action = byRequestId(actionRequestId);
        return action == null || action.getResponsePayload() == null ? null
            : jsonMapper.readValue(action.getResponsePayload(), RemoteCreditActionVo.class);
    }

    private RemoteCreditActionVo perform(RemoteCreditActionBo command) {
        RemoteCreditActionVo receipt = success(command);
        switch (command.getActionType()) {
            case "FREEZE", "UNFREEZE", "INCREASE_LIMIT", "REDUCE_LIMIT" -> {
                CreditLineVo line = resolveLine(command);
                if ("FREEZE".equals(command.getActionType())) {
                    lineService.freeze(line.getLineId(), command.getReason());
                } else if ("UNFREEZE".equals(command.getActionType())) {
                    lineService.unfreeze(line.getLineId(), command.getReason());
                } else {
                    if ("INCREASE_LIMIT".equals(command.getActionType())
                        && (command.getAmount() == null || line.getTotalAmount() == null
                        || command.getAmount().compareTo(line.getTotalAmount()) <= 0)) {
                        throw new ServiceException("提额目标额度必须高于当前总额度");
                    }
                    lineService.adjustTotal(line.getLineId(), command.getAmount(), command.getReason(),
                        "RISK_ACTION", command.getActionRequestId());
                }
                CreditLineVo current = lineService.selectLineById(line.getLineId());
                if (current != null) {
                    receipt.setLineStatus(current.getBizStatus());
                    receipt.setTotalAmount(current.getTotalAmount());
                    receipt.setAvailableAmount(current.getAvailableAmount());
                }
            }
            case "COLLECTION" -> {
                if (command.getLoanContractId() == null || command.getCustomerId() == null) {
                    throw new ServiceException("催收建议缺少借据或客户关联");
                }
                CollectionRecordBo record = new CollectionRecordBo();
                record.setLoanContractId(command.getLoanContractId());
                record.setCustomerId(command.getCustomerId());
                record.setScheduleId(command.getScheduleId());
                record.setRiskAlertId(command.getAlertId());
                record.setRiskActionRequestId(command.getActionRequestId());
                record.setCollectionType(StringUtils.blankToDefault(command.getCollectionType(), "SYSTEM"));
                record.setCollector("risk-system");
                record.setCollectionResult("SUGGESTED");
                record.setContent(StringUtils.blankToDefault(command.getCollectionContent(), command.getReason()));
                receipt.setCollectionRecordId(collectionRecordService.insertRecord(record));
            }
            case "STEP_UP" -> {
                if (stepUpService == null) {
                    throw new ServiceException("风险加验服务未启用");
                }
                CreditRiskStepUpService.StepUpCreationResult created = stepUpService.createFromAction(command);
                receipt.getVerificationOrderIds().addAll(created.verificationOrderIds());
                receipt.getRequiredVerifications().addAll(created.requiredVerifications());
                receipt.setRemainingAttempts(created.remainingAttempts());
                receipt.setVerificationExpireTime(created.verificationExpireTime());
            }
            case "OBSERVE", "MANUAL_CHECK" -> {
                // 观察和人工核查仅确认任务接收，不产生额度或催收账务副作用
            }
            default -> throw new ServiceException("不支持的风险处置类型");
        }
        return receipt;
    }

    private CreditLineVo resolveLine(RemoteCreditActionBo command) {
        CreditLineVo line = command.getLineId() == null ? null : lineService.selectLineById(command.getLineId());
        if (line == null && command.getCreditContractId() != null) {
            line = lineService.selectLineByContractId(command.getCreditContractId());
        }
        if (line == null) {
            throw new ServiceException("风险处置额度账户不存在");
        }
        if (command.getCustomerId() != null && !Objects.equals(command.getCustomerId(), line.getCustomerId())
            || command.getCreditContractId() != null
            && !Objects.equals(command.getCreditContractId(), line.getCreditContractId())) {
            throw new ServiceException("风险处置与客户或授信合同不一致");
        }
        return line;
    }

    private void validate(RemoteCreditActionBo command) {
        if (command == null || StringUtils.isBlank(command.getActionRequestId())) {
            throw new ServiceException("actionRequestId不能为空");
        }
        if (!ACTION_TYPES.contains(command.getActionType())) {
            throw new ServiceException("不支持的风险处置类型:" + command.getActionType());
        }
    }

    private CreditRiskAction byRequestId(String requestId) {
        return actionMapper.selectByRequestId(requestId);
    }

    private RemoteCreditActionVo success(RemoteCreditActionBo command) {
        RemoteCreditActionVo receipt = new RemoteCreditActionVo();
        receipt.setActionRequestId(command.getActionRequestId());
        receipt.setActionType(command.getActionType());
        receipt.setStatus("SUCCESS");
        return receipt;
    }

    private RemoteCreditActionVo rejected(RemoteCreditActionBo command, String receiptNo, String reason, String hash) {
        RemoteCreditActionVo receipt = success(command);
        receipt.setStatus("REJECTED");
        receipt.setReceiptNo(receiptNo);
        receipt.setReason(reason);
        receipt.setRequestHash(hash);
        receipt.setFinishedTime(LocalDateTime.now());
        return receipt;
    }
}

package com.folypay.credit.admin.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.credit.admin.domain.bo.CreditIntakeRecoverBo;
import com.folypay.credit.admin.domain.vo.CreditCommandReceiptVo;
import com.folypay.credit.admin.domain.vo.CreditIntakeDetailVo;
import com.folypay.credit.admin.domain.vo.CreditIntakeRawPayloadVo;
import com.folypay.credit.admin.domain.vo.CreditIntakeRecoveryVo;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditApplyPayload;
import com.folypay.credit.domain.CreditCustomerConsent;
import com.folypay.credit.domain.CreditCustomer;
import com.folypay.credit.domain.CreditOutboxEvent;
import com.folypay.credit.domain.FlowNodeLog;
import com.folypay.credit.domain.bo.CreditApplyBo;
import com.folypay.credit.domain.vo.CreditApplyPayloadVo;
import com.folypay.credit.domain.vo.CreditApplyVo;
import com.folypay.credit.domain.vo.FlowNodeLogVo;
import com.folypay.credit.enums.CreditLineStatusEnum;
import com.folypay.credit.enums.GrantBizStatusEnum;
import com.folypay.credit.enums.ProcessStatusEnum;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditApplyPayloadMapper;
import com.folypay.credit.mapper.CreditCustomerConsentMapper;
import com.folypay.credit.mapper.CreditCustomerMapper;
import com.folypay.credit.mapper.CreditOutboxEventMapper;
import com.folypay.credit.mapper.FlowNodeLogMapper;
import com.folypay.credit.service.impl.CreditOutboxEventServiceImpl;
import com.folypay.credit.service.impl.CreditRiskDecisionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 进件运营查询与恢复命令。普通详情只返回报文结构摘要；原始报文独立权限并记录访问审计。
 */
@Service
@RequiredArgsConstructor
public class CreditIntakeAdminService {

    private final CreditApplyMapper applyMapper;
    private final CreditCustomerMapper customerMapper;
    private final CreditApplyPayloadMapper payloadMapper;
    private final CreditCustomerConsentMapper consentMapper;
    private final FlowNodeLogMapper flowNodeLogMapper;
    private final CreditOutboxEventMapper outboxMapper;
    private final CreditAdminCommandExecutor commandExecutor;
    private final CreditAdminAccessLogService accessLogService;
    private final CreditPayloadSummaryService payloadSummaryService;
    private final CreditRiskDecisionService riskDecisionService;

    public PageResult<CreditApplyVo> page(CreditApplyBo bo, PageQuery pageQuery) {
        Map<String, Object> params = bo.getParams();
        Page<CreditApplyVo> page = applyMapper.selectAdminPage(pageQuery.build(),
            QueryBuilder.lambda(CreditApply.class)
                .eqIfText(CreditApply::getApplyNo, bo.getApplyNo())
                .eqIfText(CreditApply::getPartnerReqNo, bo.getPartnerReqNo())
                .eqIfText(CreditApply::getMallOrderNo, bo.getMallOrderNo())
                .eqIfPresent(CreditApply::getCustomerId, bo.getCustomerId())
                .eqIfPresent(CreditApply::getProductId, bo.getProductId())
                .eqIfText(CreditApply::getProcessStatus, bo.getProcessStatus())
                .eqIfText(CreditApply::getBizStatus, bo.getBizStatus())
                .eqIfText(CreditApply::getRiskResult, bo.getRiskResult())
                .eqIfText(CreditApply::getRiskFinalFlag, bo.getRiskFinalFlag())
                .eqIfText(CreditApply::getApplyChannel, bo.getApplyChannel())
                .betweenParams(CreditApply::getCreateTime, params, "beginTime", "endTime")
                .orderByDesc(CreditApply::getApplyId)
                .build());
        enrichCustomerNames(page.getRecords());
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    private void enrichCustomerNames(List<CreditApplyVo> records) {
        List<Long> applyIds = records.stream().map(CreditApplyVo::getApplyId)
            .filter(java.util.Objects::nonNull).distinct().toList();
        if (applyIds.isEmpty()) {
            return;
        }
        Map<Long, String> names = new java.util.HashMap<>();
        customerMapper.selectAdminList(QueryBuilder.lambda(CreditCustomer.class)
                .in(CreditCustomer::getApplyId, applyIds).orderByDesc(CreditCustomer::getId).build())
            .forEach(customer -> names.putIfAbsent(customer.getApplyId(), customer.getCustomerName()));
        records.forEach(record -> record.setCustomerName(names.get(record.getApplyId())));
    }

    public CreditIntakeDetailVo detail(Long applyId) {
        CreditApplyVo apply = requiredApply(applyId);
        CreditApplyPayloadVo payload = latestPayload(applyId);
        CreditIntakeDetailVo vo = new CreditIntakeDetailVo();
        vo.setApply(apply);
        vo.setApplyVersion(versionOf(apply));
        vo.setPayloadSummary(payloadSummaryService.summarize(payload == null ? null : payload.getPayload()));
        vo.setConsents(consentMapper.selectVoList(QueryBuilder.lambda(CreditCustomerConsent.class)
            .eq(CreditCustomerConsent::getApplyId, applyId)
            .orderByAsc(CreditCustomerConsent::getId).build()));
        List<FlowNodeLogVo> nodes = flowNodeLogMapper.selectVoList(QueryBuilder.lambda(FlowNodeLog.class)
            .eq(FlowNodeLog::getBizType, "CREDIT")
            .eq(FlowNodeLog::getBizNo, apply.getApplyNo())
            .orderByAsc(FlowNodeLog::getNodeSeq)
            .orderByAsc(FlowNodeLog::getLogId)
            .build());
        // 节点入参/出参可能包含报文原件，普通详情只保留节点元数据。
        nodes.forEach(node -> {
            node.setInputData(null);
            node.setOutputData(null);
        });
        vo.setFlowNodes(nodes);
        vo.setRecovery(recovery(apply, findLatestOutbox(applyId)));
        vo.setRawPayloadAvailable(payload != null);
        return vo;
    }

    /**
     * 读取原始报文前必须记录访问审计；控制器入口使用 credit:intake:raw 独立权限。
     */
    public CreditIntakeRawPayloadVo rawPayload(Long applyId, String actorId) {
        CreditApplyVo apply = requiredApply(applyId);
        CreditApplyPayloadVo payload = latestPayload(applyId);
        accessLogService.record(actorId, "VIEW_RAW_PAYLOAD", "CREDIT_INTAKE",
            String.valueOf(applyId), payload != null, payload == null ? "原始报文不存在" : "查看进件原始报文", null);
        if (payload == null) {
            throw new ServiceException("原始报文不存在");
        }
        CreditIntakeRawPayloadVo vo = new CreditIntakeRawPayloadVo();
        vo.setId(payload.getId());
        vo.setApplyId(payload.getApplyId());
        vo.setSeqNo(payload.getSeqNo());
        vo.setPartnerReqNo(payload.getPartnerReqNo());
        vo.setPayload(payload.getPayload());
        vo.setReceiveTime(payload.getReceiveTime());
        return vo;
    }

    /**
     * 触发同一进件风险请求恢复；不创建新申请、不更换 requestId。相同 requestId 重放不再执行恢复。
     */
    @SuppressWarnings("unchecked")
    public CreditCommandReceiptVo recover(Long applyId, CreditIntakeRecoverBo bo, String actorId) {
        if (bo.getReason() == null || bo.getReason().isBlank()) {
            throw new ServiceException("进件恢复原因不能为空");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("expectedVersion", bo.getExpectedVersion());
        payload.put("reason", bo.getReason());
        CreditCommandReceiptVo receipt = commandExecutor.execute(bo.getRequestId(), "INTAKE_RECOVER",
            applyId, actorId, payload, () -> {
                CreditApplyVo latest = requiredApply(applyId);
                if (!versionOf(latest).equals(bo.getExpectedVersion())) {
                    throw new ServiceException("进件版本已变化，请刷新后重试");
                }
                if (!GrantBizStatusEnum.APPLYING.getCode().equals(latest.getBizStatus())) {
                    throw new ServiceException("当前业务状态不需要恢复:" + latest.getBizStatus());
                }
                if (ProcessStatusEnum.SUCCESS.getCode().equals(latest.getProcessStatus())) {
                    return Map.of("outboxId", 0L, "message", "进件已处理成功，无需恢复");
                }
                CreditOutboxEvent outbox = findLatestOutbox(applyId);
                if (outbox == null) {
                    throw new ServiceException("未找到原进件风险请求，无法按原请求号恢复");
                }
                if ("DEAD".equals(outbox.getPublishStatus())
                    || (outbox.getRetryCount() != null && outbox.getMaxRetryCount() != null
                    && outbox.getRetryCount() >= outbox.getMaxRetryCount())) {
                    LocalDateTime now = LocalDateTime.now();
                    outbox.setPublishStatus("RETRY");
                    outbox.setRetryCount(0);
                    outbox.setNextRetryTime(now);
                    outbox.setLastError(null);
                    outboxMapper.updateById(outbox);
                }
                Map<String, Object> result = new LinkedHashMap<>();
                result.put("outboxId", outbox.getOutboxId());
                result.put("requestId", outbox.getRequestId());
                result.put("message", "已按原进件请求触发恢复");
                return result;
            });
        Object resultValue = receipt.getResult();
        Map<String, Object> result = resultValue instanceof Map<?, ?>
            ? new LinkedHashMap<>((Map<String, Object>) resultValue) : new LinkedHashMap<>();
        Long outboxId = result.get("outboxId") instanceof Number number ? number.longValue() : null;
        if (!receipt.isIdempotentReplay() && outboxId != null && outboxId > 0) {
            riskDecisionService.process(outboxId);
        }
        CreditApplyVo latest = requiredApply(applyId);
        result.put("processStatus", latest.getProcessStatus());
        result.put("bizStatus", latest.getBizStatus());
        result.put("applyVersion", versionOf(latest));
        receipt.setResult(result);
        return receipt;
    }

    private CreditApplyVo requiredApply(Long applyId) {
        CreditApplyVo apply = applyId == null ? null : applyMapper.selectAdminById(applyId);
        if (apply == null) {
            throw new ServiceException("进件不存在或无权访问");
        }
        return apply;
    }

    private CreditApplyPayloadVo latestPayload(Long applyId) {
        List<CreditApplyPayloadVo> rows = payloadMapper.selectVoList(
            Wrappers.<CreditApplyPayload>lambdaQuery()
                .eq(CreditApplyPayload::getApplyId, applyId)
                .orderByDesc(CreditApplyPayload::getId)
                .last("limit 1"));
        return rows.isEmpty() ? null : rows.getFirst();
    }

    private CreditOutboxEvent findLatestOutbox(Long applyId) {
        List<CreditOutboxEvent> rows = outboxMapper.selectList(Wrappers.<CreditOutboxEvent>lambdaQuery()
            .eq(CreditOutboxEvent::getSceneCode, "CREDIT")
            .eq(CreditOutboxEvent::getEventType, CreditOutboxEventServiceImpl.EVENT_TYPE)
            .eq(CreditOutboxEvent::getAggregateId, String.valueOf(applyId))
            .orderByDesc(CreditOutboxEvent::getOutboxId)
            .last("limit 1"));
        return rows.isEmpty() ? null : rows.getFirst();
    }

    private CreditIntakeRecoveryVo recovery(CreditApplyVo apply, CreditOutboxEvent outbox) {
        CreditIntakeRecoveryVo vo = new CreditIntakeRecoveryVo();
        vo.setRecoveryStatus(resolveRecoveryStatus(apply, outbox));
        if (outbox != null) {
            vo.setOutboxId(outbox.getOutboxId());
            vo.setRequestId(outbox.getRequestId());
            vo.setPublishStatus(outbox.getPublishStatus());
            vo.setRetryCount(outbox.getRetryCount());
            vo.setMaxRetryCount(outbox.getMaxRetryCount());
            vo.setNextRetryTime(outbox.getNextRetryTime());
            vo.setLastRetryTime(outbox.getLastRetryTime());
            vo.setLastError(truncate(outbox.getLastError(), 500));
            vo.setDecisionId(outbox.getDecisionId());
        }
        return vo;
    }

    private String resolveRecoveryStatus(CreditApplyVo apply, CreditOutboxEvent outbox) {
        if (outbox == null) {
            return "NONE";
        }
        if (ProcessStatusEnum.FAIL.getCode().equals(apply.getProcessStatus())
            && GrantBizStatusEnum.APPLYING.getCode().equals(apply.getBizStatus())) {
            return "DEAD".equals(outbox.getPublishStatus()) ? "MANUAL" : "RECOVERABLE";
        }
        if (ProcessStatusEnum.PENDING.getCode().equals(apply.getProcessStatus())
            || ProcessStatusEnum.PROCESSING.getCode().equals(apply.getProcessStatus())) {
            return "RECOVERING";
        }
        if (ProcessStatusEnum.SUCCESS.getCode().equals(apply.getProcessStatus())) {
            return "RECOVERED";
        }
        return "MANUAL";
    }

    private static String versionOf(CreditApplyVo apply) {
        return apply.getUpdateTime() == null ? "" : apply.getUpdateTime().toString();
    }

    private static String truncate(String value, int max) {
        if (value == null || value.length() <= max) {
            return value;
        }
        return value.substring(0, max);
    }
}

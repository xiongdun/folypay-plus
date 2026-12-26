package com.folypay.credit.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.core.CreditRiskEventFactory;
import com.folypay.credit.domain.CollectionRecord;
import com.folypay.credit.domain.CreditCollectionCase;
import com.folypay.credit.domain.CreditCollectionPromise;
import com.folypay.credit.domain.bo.StructuredCollectionRecordBo;
import com.folypay.credit.mapper.CollectionRecordMapper;
import com.folypay.credit.mapper.CreditCollectionCaseMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 结构化催记受理：保存结构化结果报文、创建待跟踪承诺、驱动案件与风险事件回流，
 * 按请求回执号保证重复提交幂等，文本仅作为补充证据。
 */
@RequiredArgsConstructor
@Service
public class CreditCollectionStructuredService {

    private static final Set<String> CONTACT_IDENTITIES = Set.of(
        "CUSTOMER", "SELF", "THIRD_PARTY", "NON_SELF", "UNKNOWN");

    private final CollectionRecordMapper recordMapper;
    private final CreditCollectionCaseMapper caseMapper;
    private final CreditCollectionPromiseService promiseService;
    private final ICreditOutboxEventService outboxEventService;
    private final JsonMapper jsonMapper;

    /** 受理结构化催记并产生一次风险回流事件。 */
    @Transactional(rollbackFor = Exception.class)
    public CollectionRecord record(StructuredCollectionRecordBo bo, String actorId) {
        if (bo == null || StringUtils.isBlank(bo.getRequestId())) {
            throw new ServiceException("催记请求编号不能为空");
        }
        if (bo.getLoanContractId() == null) {
            throw new ServiceException("催记缺少借据ID");
        }
        String receiptNo = receiptNo(bo.getRequestId().trim());
        CollectionRecord existing = recordMapper.selectByReceiptNo(receiptNo);
        if (existing != null) {
            return existing;
        }
        if (StringUtils.isBlank(bo.getCollectionType())) {
            throw new ServiceException("催记触达方式不能为空");
        }
        String identity = StringUtils.isBlank(bo.getContactIdentity()) ? ""
            : bo.getContactIdentity().trim().toUpperCase(Locale.ROOT);
        if (!CONTACT_IDENTITIES.contains(identity)) {
            throw new ServiceException("不支持的联系人身份: " + bo.getContactIdentity());
        }
        String resultInput = StringUtils.isBlank(bo.getContactResult()) ? bo.getCollectionResult() : bo.getContactResult();
        if (StringUtils.isBlank(resultInput)) {
            throw new ServiceException("催记联系结果不能为空");
        }
        String result = normalizeResult(resultInput);
        CreditCollectionCase collectionCase = resolveCase(bo, actorId);
        Long customerId = bo.getCustomerId() != null ? bo.getCustomerId() : collectionCase.getCustomerId();
        if (customerId == null) {
            throw new ServiceException("催记缺少客户ID");
        }
        String channel = StringUtils.isBlank(bo.getCollectionChannel())
            ? bo.getCollectionType().trim().toUpperCase(Locale.ROOT) : bo.getCollectionChannel().trim().toUpperCase(Locale.ROOT);
        CreditCollectionPromise promise = null;
        if ("PROMISE_PAY".equals(result)) {
            if (bo.getPromiseDate() == null || bo.getPromiseAmount() == null || bo.getPromiseAmount().signum() <= 0) {
                throw new ServiceException("承诺还款必须登记承诺日期和大于0的承诺金额");
            }
            promise = promiseService.createPromise(collectionCase.getCaseId(), bo.getLoanContractId(), customerId,
                bo.getPromiseDate(), bo.getPromiseAmount(), channel,
                StringUtils.blankToDefault(bo.getCollector(), actorId));
        } else if (bo.getPromiseDate() != null && bo.getPromiseAmount() != null && bo.getPromiseAmount().signum() > 0) {
            promise = promiseService.createPromise(collectionCase.getCaseId(), bo.getLoanContractId(), customerId,
                bo.getPromiseDate(), bo.getPromiseAmount(), channel,
                StringUtils.blankToDefault(bo.getCollector(), actorId));
        }
        boolean complaint = Boolean.TRUE.equals(bo.getComplaintFlag()) || "COMPLAINT".equals(result);
        boolean lostContact = Boolean.TRUE.equals(bo.getLostContactFlag()) || "LOST_CONTACT".equals(result);
        boolean wrongNumber = Boolean.TRUE.equals(bo.getWrongNumberFlag()) || "WRONG_NUMBER".equals(result);
        boolean partialRepayment = Boolean.TRUE.equals(bo.getPartialRepaymentFlag())
            || "PARTIAL_REPAYMENT".equals(result);
        boolean nonSelf = Boolean.TRUE.equals(bo.getNonSelfFlag())
            || "NON_SELF".equals(identity) || "THIRD_PARTY".equals(identity);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("requestId", bo.getRequestId().trim());
        payload.put("receiptNo", receiptNo);
        payload.put("caseId", collectionCase.getCaseId());
        payload.put("collectionType", bo.getCollectionType().trim().toUpperCase(Locale.ROOT));
        payload.put("contactChannel", channel);
        payload.put("contactIdentity", identity);
        payload.put("contactResult", result);
        payload.put("rejectReason", StringUtils.blankToDefault(bo.getRejectReason(), ""));
        payload.put("complaintFlag", complaint ? "Y" : "N");
        payload.put("lostContactFlag", lostContact ? "Y" : "N");
        payload.put("wrongNumberFlag", wrongNumber ? "Y" : "N");
        payload.put("partialRepaymentFlag", partialRepayment ? "Y" : "N");
        payload.put("nonSelfFlag", nonSelf ? "Y" : "N");
        payload.put("nextFollowTime", bo.getNextFollowTime());
        payload.put("collectorActor", StringUtils.blankToDefault(actorId, ""));
        if (promise != null) {
            payload.put("promiseId", promise.getPromiseId());
            payload.put("promiseNo", promise.getPromiseNo());
            payload.put("promiseDate", promise.getPromiseDate());
            payload.put("promiseAmount", promise.getPromiseAmount());
            payload.put("promiseStatus", promise.getPromiseStatus());
        }
        LocalDateTime now = LocalDateTime.now();
        CollectionRecord record = new CollectionRecord();
        long id = IdWorker.getId();
        record.setRecordId(id);
        record.setLoanContractId(bo.getLoanContractId());
        record.setCustomerId(customerId);
        record.setScheduleId(bo.getScheduleId());
        record.setOverdueDays(bo.getOverdueDays() == null ? 0 : bo.getOverdueDays());
        record.setCollectionType(bo.getCollectionType().trim().toUpperCase(Locale.ROOT));
        record.setCollector(StringUtils.isBlank(bo.getCollector()) ? StringUtils.blankToDefault(actorId, "") : bo.getCollector());
        record.setCollectionResult(result);
        record.setPromiseDate(bo.getPromiseDate() == null ? null : bo.getPromiseDate().atStartOfDay());
        record.setContent(StringUtils.blankToDefault(bo.getContent(), ""));
        record.setAttachmentUrl(StringUtils.blankToDefault(bo.getAttachmentUrl(), ""));
        record.setNextFollowTime(bo.getNextFollowTime());
        record.setRiskAlertId(bo.getRiskAlertId());
        record.setRiskActionRequestId(bo.getRiskActionRequestId());
        record.setCaseId(collectionCase.getCaseId());
        record.setStructuredResult(result);
        record.setStructuredPayload(jsonMapper.writeValueAsString(payload));
        record.setPromiseAmount(bo.getPromiseAmount());
        record.setContactChannel(channel);
        record.setReceiptNo(receiptNo);
        record.setRemark(StringUtils.blankToDefault(bo.getRemark(), ""));
        record.setDelFlag("0");
        record.setCreateTime(now);
        record.setUpdateTime(now);
        if (recordMapper.insert(record) <= 0) {
            throw new ServiceException("催记保存失败");
        }
        outboxEventService.enqueuePostloanEvent(CreditRiskEventFactory.collectionResult(record));
        return record;
    }

    /** 查询借据结构化催记时间线。 */
    public List<CollectionRecord> listByLoanContract(Long loanContractId) {
        if (loanContractId == null) {
            return List.of();
        }
        List<CollectionRecord> records = recordMapper.selectList(com.folypay.common.mybatis.core.query.QueryBuilder
            .lambda(CollectionRecord.class)
            .eq(CollectionRecord::getLoanContractId, loanContractId)
            .orderByAsc(CollectionRecord::getCreateTime)
            .orderByAsc(CollectionRecord::getRecordId)
            .build());
        return records == null ? List.of() : records;
    }

    private CreditCollectionCase resolveCase(StructuredCollectionRecordBo bo, String actorId) {
        CreditCollectionCase collectionCase = bo.getCaseId() == null ? null : caseMapper.selectById(bo.getCaseId());
        if (collectionCase == null) {
            collectionCase = caseMapper.selectActiveByLoanContract(bo.getLoanContractId());
        }
        if (collectionCase != null) {
            return collectionCase;
        }
        if (bo.getCustomerId() == null) {
            throw new ServiceException("催记缺少关联案件或客户ID");
        }
        CreditCollectionCase created = new CreditCollectionCase();
        long id = IdWorker.getId();
        created.setCaseId(id);
        created.setCaseNo("CC-" + id);
        created.setLoanContractId(bo.getLoanContractId());
        created.setCustomerId(bo.getCustomerId());
        created.setProductId(null);
        created.setOverdueDays(bo.getOverdueDays() == null ? 0 : bo.getOverdueDays());
        created.setOverdueAmount(BigDecimal.ZERO);
        created.setRemainingPeriods(0);
        created.setRegionCode("");
        created.setRiskLevel("");
        created.setChannel("");
        created.setCaseStatus("NEW");
        created.setPriority(0);
        created.setStrategyVersion("");
        created.setQueueCode("UNASSIGNED");
        created.setOwnerId("");
        created.setOwnerType("");
        created.setVersion(0);
        created.setRemark("CREATED_BY_COLLECTION_RECORD_BY=" + StringUtils.blankToDefault(actorId, ""));
        created.setDelFlag("0");
        if (caseMapper.insert(created) <= 0) {
            throw new ServiceException("催记关联催收案件创建失败");
        }
        return created;
    }

    private String normalizeResult(String input) {
        String value = input.trim().toUpperCase(Locale.ROOT);
        if (value.contains("PROMISE")) {
            return "PROMISE_PAY";
        }
        if (value.contains("LOST")) {
            return "LOST_CONTACT";
        }
        if (value.contains("COMPLAINT")) {
            return "COMPLAINT";
        }
        if (value.contains("NON_SELF") || value.contains("NOT_SELF")) {
            return "NON_SELF";
        }
        if (value.contains("WRONG_NUMBER")) {
            return "WRONG_NUMBER";
        }
        if (value.contains("PARTIAL")) {
            return "PARTIAL_REPAYMENT";
        }
        if (value.contains("REFUSE") || value.contains("REJECT")) {
            return "REFUSE";
        }
        return value;
    }

    private String receiptNo(String requestId) {
        String raw = "CR-" + requestId;
        if (raw.length() <= 64) {
            return raw;
        }
        return "CR-" + com.folypay.common.encrypt.utils.EncryptUtils.encryptBySha256(requestId).substring(0, 61);
    }
}

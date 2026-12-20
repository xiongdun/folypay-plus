package com.folypay.credit.admin.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.credit.admin.config.CreditAdminProperties;
import com.folypay.credit.admin.domain.CreditAdminCollectionCase;
import com.folypay.credit.admin.domain.bo.CreditCollectionAssignBo;
import com.folypay.credit.admin.domain.bo.CreditCollectionClaimBo;
import com.folypay.credit.admin.domain.bo.CreditCollectionFollowupBo;
import com.folypay.credit.admin.domain.bo.CreditCollectionQueueQueryBo;
import com.folypay.credit.admin.domain.vo.CreditCollectionAdminDetailVo;
import com.folypay.credit.admin.domain.vo.CreditCollectionAttachmentVo;
import com.folypay.credit.admin.domain.vo.CreditCollectionCaseVo;
import com.folypay.credit.admin.domain.vo.CreditCollectionQueueItemVo;
import com.folypay.credit.admin.domain.vo.CreditCommandReceiptVo;
import com.folypay.credit.admin.mapper.CreditAdminCollectionCaseMapper;
import com.folypay.credit.admin.mapper.CreditCollectionAdminMapper;
import com.folypay.credit.domain.CollectionRecord;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.RepaySchedule;
import com.folypay.credit.domain.bo.CollectionRecordBo;
import com.folypay.credit.domain.vo.CollectionRecordVo;
import com.folypay.credit.domain.vo.LoanContractVo;
import com.folypay.credit.domain.vo.RepayScheduleVo;
import com.folypay.credit.mapper.CollectionRecordMapper;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.mapper.RepayScheduleMapper;
import com.folypay.credit.service.ICollectionRecordService;
import com.folypay.resource.api.RemoteFileService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 催收工作队列、并发领取、分派、人工跟进与受控附件读取。
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class CreditCollectionAdminService {

    private final CreditCollectionAdminMapper queueMapper;
    private final CreditAdminCollectionCaseMapper caseMapper;
    private final LoanContractMapper loanContractMapper;
    private final RepayScheduleMapper scheduleMapper;
    private final CollectionRecordMapper recordMapper;
    private final ICollectionRecordService collectionRecordService;
    private final CreditAdminCommandExecutor commandExecutor;
    private final CreditAdminAccessLogService accessLogService;
    private final CreditAdminProperties properties;

    @DubboReference(check = false, timeout = 1200, retries = 0)
    private RemoteFileService remoteFileService;

    public PageResult<CreditCollectionQueueItemVo> queue(CreditCollectionQueueQueryBo bo, PageQuery pageQuery) {
        int pageNum = pageQuery.getPageNum() == null ? 1 : Math.max(1, pageQuery.getPageNum());
        int requestedSize = pageQuery.getPageSize() == null ? 10 : pageQuery.getPageSize();
        int pageSize = Math.min(Math.max(1, requestedSize), properties.getMaxPageSize());
        long total = queueMapper.countQueue(bo);
        long offset = (long) (pageNum - 1) * pageSize;
        List<CreditCollectionQueueItemVo> rows = total <= offset ? List.of()
            : queueMapper.selectQueue(bo, offset, pageSize);
        LocalDateTime now = LocalDateTime.now();
        rows.forEach(item -> item.setMaxOverdueDays(item.getEarliestDueDate() == null ? 0L
            : Math.max(0L, Duration.between(item.getEarliestDueDate(), now).toDays())));
        return PageResult.build(rows, total);
    }

    public CreditCollectionAdminDetailVo detail(Long loanContractId) {
        LoanContractVo contract = requiredContract(loanContractId);
        CreditCollectionAdminDetailVo vo = new CreditCollectionAdminDetailVo();
        vo.setLoanContract(contract);
        CreditAdminCollectionCase collectionCase = caseMapper.lambda()
            .eq(CreditAdminCollectionCase::getLoanContractId, loanContractId).one();
        vo.setCollectionCase(collectionCase == null ? null : toCaseVo(collectionCase));
        LocalDateTime now = LocalDateTime.now();
        List<RepayScheduleVo> schedules = scheduleMapper.selectVoList(QueryBuilder.lambda(RepaySchedule.class)
            .eq(RepaySchedule::getLoanContractId, loanContractId)
            .orderByAsc(RepaySchedule::getPeriod).build());
        schedules.forEach(schedule -> schedule.setOverdueDays(schedule.getDueDate() != null
            && !"PAID".equals(schedule.getBizStatus()) && schedule.getDueDate().isBefore(now)
            ? Math.max(0L, Duration.between(schedule.getDueDate(), now).toDays()) : 0L));
        vo.setSchedules(schedules);
        List<CollectionRecordVo> records = recordMapper.selectVoList(QueryBuilder.lambda(CollectionRecord.class)
            .eq(CollectionRecord::getLoanContractId, loanContractId)
            .orderByDesc(CollectionRecord::getCreateTime)
            .orderByDesc(CollectionRecord::getRecordId).build());
        records.forEach(this::decorateRecord);
        vo.setRecords(records);
        return vo;
    }

    /**
     * 并发领取：案件表按借据唯一，插入竞争失败后读取已提交归属；条件更新保证只有一方成功。
     */
    public CreditCommandReceiptVo claim(Long loanContractId, CreditCollectionClaimBo bo, String actorId) {
        return commandExecutor.execute(bo.getRequestId(), "COLLECTION_CLAIM", loanContractId, actorId,
            Map.of("loanContractId", loanContractId), () -> {
                requiredClaimableContract(loanContractId);
                CreditAdminCollectionCase existing = caseMapper.lambda()
                    .eq(CreditAdminCollectionCase::getLoanContractId, loanContractId).one();
                if (existing == null) {
                    CreditAdminCollectionCase created = newCase(loanContractId, actorId, actorId);
                    try {
                        caseMapper.insert(created);
                        return toCaseVo(created);
                    } catch (DuplicateKeyException race) {
                        existing = selectCaseForUpdate(loanContractId);
                        if (existing == null) {
                            throw new ServiceException("案件领取发生并发变化，请刷新后重试");
                        }
                    }
                }
                return claimExisting(existing, actorId);
            });
    }

    /**
     * 主管分派或重新分派负责人；版本条件保证并发分派与领取只有一个有效更新。
     */
    public CreditCommandReceiptVo assign(Long loanContractId, CreditCollectionAssignBo bo, String actorId) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("ownerId", bo.getOwnerId());
        payload.put("ownerName", bo.getOwnerName());
        return commandExecutor.execute(bo.getRequestId(), "COLLECTION_ASSIGN", loanContractId, actorId, payload,
            () -> {
                requiredClaimableContract(loanContractId);
                CreditAdminCollectionCase existing = caseMapper.lambda()
                    .eq(CreditAdminCollectionCase::getLoanContractId, loanContractId).one();
                String ownerName = StringUtils.blankToDefault(bo.getOwnerName(), bo.getOwnerId());
                if (existing == null) {
                    try {
                        CreditAdminCollectionCase created = newCase(loanContractId, bo.getOwnerId(), ownerName);
                        caseMapper.insert(created);
                        return toCaseVo(created);
                    } catch (DuplicateKeyException race) {
                        existing = selectCaseForUpdate(loanContractId);
                        if (existing == null) {
                            throw new ServiceException("案件分派发生并发变化，请刷新后重试");
                        }
                    }
                }
                return reassignExisting(existing, bo.getOwnerId(), ownerName);
            });
    }

    /**
     * 追加人工催收记录：只追加不覆盖历史；记录来源为人工登记，不代表供应商发送成功。
     */
    public CreditCommandReceiptVo followup(Long loanContractId, CreditCollectionFollowupBo bo, String actorId) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("scheduleId", bo.getScheduleId());
        payload.put("collectionType", bo.getCollectionType());
        payload.put("collectionResult", bo.getCollectionResult());
        payload.put("promiseDate", bo.getPromiseDate());
        payload.put("content", bo.getContent());
        payload.put("attachmentUrl", bo.getAttachmentUrl());
        payload.put("nextFollowTime", bo.getNextFollowTime());
        payload.put("remark", bo.getRemark());
        return commandExecutor.execute(bo.getRequestId(), "COLLECTION_FOLLOWUP", loanContractId, actorId, payload,
            () -> {
                LoanContractVo contract = requiredContract(loanContractId);
                CreditAdminCollectionCase collectionCase = caseMapper.lambda()
                    .eq(CreditAdminCollectionCase::getLoanContractId, loanContractId).one();
                if (collectionCase == null || !actorId.equals(collectionCase.getOwnerId())) {
                    throw new ServiceException("请先领取案件并由当前负责人登记催收");
                }
                if (bo.getScheduleId() != null) {
                    RepaySchedule schedule = scheduleMapper.selectById(bo.getScheduleId());
                    if (schedule == null || !loanContractId.equals(schedule.getLoanContractId())) {
                        throw new ServiceException("催收跟进关联的还款计划不属于当前借据");
                    }
                }
                CollectionRecordBo record = new CollectionRecordBo();
                record.setLoanContractId(loanContractId);
                record.setCustomerId(contract.getCustomerId());
                record.setScheduleId(bo.getScheduleId());
                record.setOverdueDays(overdueDays(loanContractId));
                record.setCollectionType(bo.getCollectionType().trim());
                record.setCollector(actorId);
                record.setCollectionResult(bo.getCollectionResult().trim());
                record.setPromiseDate(bo.getPromiseDate());
                record.setContent(bo.getContent().trim());
                record.setAttachmentUrl(StringUtils.blankToDefault(bo.getAttachmentUrl(), null));
                record.setNextFollowTime(bo.getNextFollowTime());
                record.setRemark(bo.getRemark());
                Long recordId = collectionRecordService.insertRecord(record);
                if (bo.getNextFollowTime() != null) {
                    boolean updated = caseMapper.lambdaUpdate()
                        .set(CreditAdminCollectionCase::getNextFollowTime, bo.getNextFollowTime())
                        .set(CreditAdminCollectionCase::getVersion, collectionCase.getVersion() + 1)
                        .set(CreditAdminCollectionCase::getUpdateTime, LocalDateTime.now())
                        .eq(CreditAdminCollectionCase::getCaseId, collectionCase.getCaseId())
                        .eq(CreditAdminCollectionCase::getVersion, collectionCase.getVersion())
                        .update();
                    if (!updated) {
                        throw new ServiceException("案件跟进信息已被并发修改，请刷新后重试");
                    }
                }
                Map<String, Object> result = new LinkedHashMap<>();
                result.put("loanContractId", loanContractId);
                result.put("recordId", recordId);
                result.put("recordSource", "MANUAL_REGISTERED");
                result.put("deliveryStatus", "MANUAL_REGISTERED");
                result.put("nextFollowTime", bo.getNextFollowTime());
                return result;
            });
    }

    public CreditCollectionAttachmentVo attachment(Long loanContractId, Long recordId, String actorId) {
        requiredContract(loanContractId);
        CollectionRecordVo record = recordId == null ? null : recordMapper.selectVoById(recordId);
        if (record == null || !loanContractId.equals(record.getLoanContractId())) {
            accessLogService.record(actorId, "VIEW_COLLECTION_ATTACHMENT", "COLLECTION_RECORD",
                String.valueOf(recordId), false, "记录不存在或不属于借据", null);
            throw new ServiceException("催收记录不存在或不属于当前借据");
        }
        if (StringUtils.isBlank(record.getAttachmentUrl())) {
            accessLogService.record(actorId, "VIEW_COLLECTION_ATTACHMENT", "COLLECTION_RECORD",
                String.valueOf(recordId), false, "该记录无附件", null);
            throw new ServiceException("该催收记录没有附件");
        }
        decorateRecord(record);
        String attachmentUrl = resolveAttachmentUrl(record, recordId, actorId);
        accessLogService.record(actorId, "VIEW_COLLECTION_ATTACHMENT", "COLLECTION_RECORD",
            String.valueOf(recordId), true, "读取受控催收附件", null);
        CreditCollectionAttachmentVo vo = new CreditCollectionAttachmentVo();
        vo.setRecordId(record.getRecordId());
        vo.setLoanContractId(record.getLoanContractId());
        vo.setCollectionType(record.getCollectionType());
        vo.setCollectionResult(record.getCollectionResult());
        vo.setAttachmentUrl(attachmentUrl);
        vo.setRecordSource(record.getRecordSource());
        vo.setDeliveryStatus(record.getDeliveryStatus());
        vo.setCollectionTime(record.getCreateTime());
        return vo;
    }

    /**
     * 非 http(s) 的附件引用必须是 resource 受控文件 ID，由 RemoteFileService 解析；资源服务不可用时局部拒绝，
     * 不将内部存储引用或临时路径透出给页面。
     */
    private String resolveAttachmentUrl(CollectionRecordVo record, Long recordId, String actorId) {
        String reference = record.getAttachmentUrl();
        if (reference.startsWith("http://") || reference.startsWith("https://")) {
            return reference;
        }
        if (remoteFileService == null) {
            accessLogService.record(actorId, "VIEW_COLLECTION_ATTACHMENT", "COLLECTION_RECORD",
                String.valueOf(recordId), false, "受控文件服务暂不可用", null);
            throw new ServiceException("受控附件服务暂不可用，请稍后重试");
        }
        try {
            String resolved = remoteFileService.selectUrlByIds(reference);
            if (StringUtils.isBlank(resolved)) {
                throw new ServiceException("受控附件不存在或不可用");
            }
            return resolved;
        } catch (RuntimeException exception) {
            log.warn("受控催收附件解析暂不可用, recordId={}", recordId);
            accessLogService.record(actorId, "VIEW_COLLECTION_ATTACHMENT", "COLLECTION_RECORD",
                String.valueOf(recordId), false, "受控文件服务暂不可用或不存在的引用", null);
            throw new ServiceException("受控附件服务暂不可用或引用无效");
        }
    }

    private CreditCollectionCaseVo claimExisting(CreditAdminCollectionCase existing, String actorId) {
        if ("CLOSED".equals(existing.getStatus())) {
            throw new ServiceException("案件已关闭，不能领取");
        }
        if (actorId.equals(existing.getOwnerId())) {
            return toCaseVo(existing);
        }
        if ("OPEN".equals(existing.getStatus()) || existing.getOwnerId() == null) {
            boolean claimed = caseMapper.lambdaUpdate()
                .set(CreditAdminCollectionCase::getStatus, "ASSIGNED")
                .set(CreditAdminCollectionCase::getOwnerId, actorId)
                .set(CreditAdminCollectionCase::getOwnerName, actorId)
                .set(CreditAdminCollectionCase::getAssignedTime, LocalDateTime.now())
                .set(CreditAdminCollectionCase::getVersion, existing.getVersion() + 1)
                .set(CreditAdminCollectionCase::getUpdateTime, LocalDateTime.now())
                .eq(CreditAdminCollectionCase::getCaseId, existing.getCaseId())
                .eq(CreditAdminCollectionCase::getVersion, existing.getVersion())
                .update();
            if (!claimed) {
                throw new ServiceException("案件领取竞争失败，请刷新查看最新归属");
            }
            return toCaseVo(requiredCase(existing.getCaseId()));
        }
        throw new ServiceException("案件已被 " + StringUtils.blankToDefault(existing.getOwnerName(), existing.getOwnerId())
            + " 领取，请刷新查看最新归属");
    }

    private CreditCollectionCaseVo reassignExisting(CreditAdminCollectionCase existing, String ownerId,
                                                    String ownerName) {
        boolean updated = caseMapper.lambdaUpdate()
            .set(CreditAdminCollectionCase::getStatus, "ASSIGNED")
            .set(CreditAdminCollectionCase::getOwnerId, ownerId)
            .set(CreditAdminCollectionCase::getOwnerName, ownerName)
            .set(CreditAdminCollectionCase::getAssignedTime, LocalDateTime.now())
            .set(CreditAdminCollectionCase::getVersion, existing.getVersion() + 1)
            .set(CreditAdminCollectionCase::getUpdateTime, LocalDateTime.now())
            .eq(CreditAdminCollectionCase::getCaseId, existing.getCaseId())
            .eq(CreditAdminCollectionCase::getVersion, existing.getVersion())
            .update();
        if (!updated) {
            throw new ServiceException("案件归属已变化，请刷新后重试");
        }
        return toCaseVo(requiredCase(existing.getCaseId()));
    }

    private CreditAdminCollectionCase newCase(Long loanContractId, String ownerId, String ownerName) {
        LocalDateTime now = LocalDateTime.now();
        CreditAdminCollectionCase created = new CreditAdminCollectionCase();
        created.setLoanContractId(loanContractId);
        created.setStatus("ASSIGNED");
        created.setOwnerId(ownerId);
        created.setOwnerName(ownerName);
        created.setAssignedTime(now);
        created.setVersion(0);
        created.setCreateTime(now);
        created.setUpdateTime(now);
        return created;
    }

    private CreditAdminCollectionCase selectCaseForUpdate(Long loanContractId) {
        return caseMapper.selectOne(Wrappers.<CreditAdminCollectionCase>lambdaQuery()
            .eq(CreditAdminCollectionCase::getLoanContractId, loanContractId)
            .last("for update"));
    }

    private CreditAdminCollectionCase requiredCase(Long caseId) {
        CreditAdminCollectionCase collectionCase = caseMapper.selectById(caseId);
        if (collectionCase == null) {
            throw new ServiceException("催收案件不存在");
        }
        return collectionCase;
    }

    private void requiredClaimableContract(Long loanContractId) {
        requiredContract(loanContractId);
        Long overdue = scheduleMapper.selectCount(Wrappers.<RepaySchedule>lambdaQuery()
            .eq(RepaySchedule::getLoanContractId, loanContractId)
            .eq(RepaySchedule::getBizStatus, "OVERDUE"));
        if (overdue == null || overdue == 0) {
            throw new ServiceException("借据当前无逾期计划，无需领取或分派催收");
        }
    }

    private LoanContractVo requiredContract(Long loanContractId) {
        LoanContractVo contract = loanContractId == null ? null : loanContractMapper.selectAdminById(loanContractId);
        if (contract == null) {
            throw new ServiceException("借据不存在或无权访问");
        }
        return contract;
    }

    private int overdueDays(Long loanContractId) {
        List<RepaySchedule> overdue = scheduleMapper.selectList(Wrappers.<RepaySchedule>lambdaQuery()
            .eq(RepaySchedule::getLoanContractId, loanContractId)
            .eq(RepaySchedule::getBizStatus, "OVERDUE")
            .orderByAsc(RepaySchedule::getDueDate));
        if (overdue.isEmpty() || overdue.getFirst().getDueDate() == null) {
            return 0;
        }
        return (int) Math.max(0L, Duration.between(overdue.getFirst().getDueDate(), LocalDateTime.now()).toDays());
    }

    private void decorateRecord(CollectionRecordVo record) {
        if (StringUtils.isNotBlank(record.getRiskActionRequestId())) {
            record.setRecordSource("RISK_ACTION");
            record.setDeliveryStatus("NOT_APPLICABLE");
        } else {
            record.setRecordSource("MANUAL_REGISTERED");
            record.setDeliveryStatus("MANUAL_REGISTERED");
        }
    }

    private CreditCollectionCaseVo toCaseVo(CreditAdminCollectionCase collectionCase) {
        CreditCollectionCaseVo vo = new CreditCollectionCaseVo();
        vo.setCaseId(collectionCase.getCaseId());
        vo.setLoanContractId(collectionCase.getLoanContractId());
        vo.setStatus(collectionCase.getStatus());
        vo.setOwnerId(collectionCase.getOwnerId());
        vo.setOwnerName(collectionCase.getOwnerName());
        vo.setAssignedTime(collectionCase.getAssignedTime());
        vo.setNextFollowTime(collectionCase.getNextFollowTime());
        vo.setVersion(collectionCase.getVersion());
        vo.setUpdateTime(collectionCase.getUpdateTime());
        return vo;
    }
}

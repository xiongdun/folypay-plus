package com.folypay.credit.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.domain.CollectionRecord;
import com.folypay.credit.domain.CreditCollectionCase;
import com.folypay.credit.domain.CreditCollectionContactTask;
import com.folypay.credit.domain.CreditCollectionPromise;
import com.folypay.credit.domain.RepayRecord;
import com.folypay.credit.domain.bo.CollectionPerformanceQueryBo;
import com.folypay.credit.domain.vo.CollectionPerformanceDetailVo;
import com.folypay.credit.domain.vo.CollectionPerformanceVo;
import com.folypay.credit.mapper.CollectionRecordMapper;
import com.folypay.credit.mapper.CreditCollectionCaseMapper;
import com.folypay.credit.mapper.CreditCollectionContactTaskMapper;
import com.folypay.credit.mapper.CreditCollectionPromiseMapper;
import com.folypay.credit.mapper.RepayRecordMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 催收员、团队与委外机构绩效统计：案件量、触达率、承诺率、兑现率、回款率、迁徙与投诉率，
 * 按权限范围过滤数据并对委外或无权敏感字段脱敏。
 */
@RequiredArgsConstructor
@Service
public class CreditCollectionPerformanceService {

    private static final Set<String> DIMENSIONS = Set.of("COLLECTOR", "TEAM", "AGENCY");
    private static final Set<String> CLOSED_STATUSES = Set.of("CLOSED");

    private final CreditCollectionCaseMapper caseMapper;
    private final CollectionRecordMapper recordMapper;
    private final CreditCollectionPromiseMapper promiseMapper;
    private final RepayRecordMapper repayRecordMapper;
    private final CreditCollectionContactTaskMapper contactTaskMapper;

    /** 按维度聚合区间内案件绩效。 */
    public List<CollectionPerformanceVo> queryPerformance(CollectionPerformanceQueryBo bo) {
        CollectionPerformanceQueryBo query = normalize(bo);
        List<CreditCollectionCase> cases = queryCases(query, null);
        Map<String, PerformanceAccumulator> groups = new LinkedHashMap<>();
        for (CreditCollectionCase collectionCase : cases) {
            String groupKey = groupKey(collectionCase, query.getDimension());
            if (StringUtils.isBlank(groupKey)) {
                continue;
            }
            PerformanceAccumulator acc = groups.computeIfAbsent(groupKey,
                key -> new PerformanceAccumulator(query.getDimension(), key, key, collectionCase.getOwnerType()));
            acc.add(collectionCase, recordsByLoan(cases, query), promisesByCase(cases, query), repaidByLoan(cases, query));
        }
        List<CollectionPerformanceVo> result = new ArrayList<>();
        for (PerformanceAccumulator acc : groups.values()) {
            result.add(acc.toVo());
        }
        result.sort(Comparator.comparing(CollectionPerformanceVo::getGroupKey));
        return result;
    }

    /** 下钻案件明细：非管理角色只能查看本人/本机构范围，越权直接拒绝，敏感字段按权限脱敏。 */
    public List<CollectionPerformanceDetailVo> drillDown(CollectionPerformanceQueryBo bo, String groupKey,
                                                         String actorId, boolean managementAllowed,
                                                         boolean sensitiveAllowed) {
        if (StringUtils.isBlank(actorId)) {
            throw new ServiceException("缺少操作人身份，拒绝查询催收绩效明细");
        }
        String effectiveGroup = StringUtils.isBlank(groupKey) ? null : groupKey.trim();
        if (!managementAllowed) {
            if (effectiveGroup != null && !effectiveGroup.equals(actorId)) {
                throw new ServiceException("无权查看其他催收员或机构的绩效明细");
            }
            effectiveGroup = actorId;
        }
        CollectionPerformanceQueryBo query = normalize(bo);
        List<CreditCollectionCase> cases = queryCases(query, effectiveGroup);
        Map<Long, List<CollectionRecord>> recordsByLoan = recordsByLoan(cases, query);
        Map<Long, List<CreditCollectionPromise>> promisesByCase = promisesByCase(cases, query);
        Map<Long, BigDecimal> repaidByLoan = repaidByLoan(cases, query);
        Map<Long, CreditCollectionContactTask> latestTaskByCase = latestTasks(cases);
        boolean masked = !managementAllowed || !sensitiveAllowed;
        List<CollectionPerformanceDetailVo> details = new ArrayList<>();
        for (CreditCollectionCase collectionCase : cases) {
            if (!belongsToGroup(collectionCase, query.getDimension(), effectiveGroup)) {
                continue;
            }
            CreditCollectionPromiseView promiseView = promiseView(promisesByCase.get(collectionCase.getCaseId()));
            List<CollectionRecord> records = recordsByLoan.getOrDefault(collectionCase.getLoanContractId(), List.of());
            CollectionPerformanceDetailVo vo = new CollectionPerformanceDetailVo();
            vo.setCaseId(collectionCase.getCaseId());
            vo.setLoanContractRef(masked ? maskRef("L", collectionCase.getLoanContractId())
                : text(collectionCase.getLoanContractId()));
            vo.setCustomerRef(masked ? maskRef("C", collectionCase.getCustomerId())
                : text(collectionCase.getCustomerId()));
            vo.setOwnerId(collectionCase.getOwnerId());
            vo.setOwnerType(collectionCase.getOwnerType());
            vo.setQueueCode(collectionCase.getQueueCode());
            vo.setCaseStatus(collectionCase.getCaseStatus());
            vo.setOverdueDays(collectionCase.getOverdueDays());
            vo.setOverdueAmount(collectionCase.getOverdueAmount());
            vo.setRecoveredAmount(repaidByLoan.getOrDefault(collectionCase.getLoanContractId(), BigDecimal.ZERO));
            vo.setPromiseCount(promiseView.total());
            vo.setKeptPromiseCount(promiseView.kept());
            vo.setComplaintFlag(records.stream().anyMatch(this::isComplaint));
            vo.setLastCollectionResult(records.isEmpty() ? "" : StringUtils.blankToDefault(
                records.get(records.size() - 1).getStructuredResult(), records.get(records.size() - 1).getCollectionResult()));
            CreditCollectionContactTask task = latestTaskByCase.get(collectionCase.getCaseId());
            vo.setContactMasked(task == null ? "" : StringUtils.blankToDefault(task.getRecipientMasked(), ""));
            vo.setSensitiveMasked(masked);
            details.add(vo);
        }
        return details;
    }

    private CollectionPerformanceQueryBo normalize(CollectionPerformanceQueryBo bo) {
        CollectionPerformanceQueryBo query = bo == null ? new CollectionPerformanceQueryBo() : bo;
        if (query.getToTime() == null) {
            query.setToTime(LocalDateTime.now());
        }
        if (query.getFromTime() == null) {
            query.setFromTime(query.getToTime().minusDays(30));
        }
        if (!query.getFromTime().isBefore(query.getToTime())) {
            throw new ServiceException("绩效查询开始时间必须早于结束时间");
        }
        String dimension = StringUtils.blankToDefault(query.getDimension(), "COLLECTOR").trim().toUpperCase(Locale.ROOT);
        if (!DIMENSIONS.contains(dimension)) {
            throw new ServiceException("绩效维度仅支持COLLECTOR、TEAM或AGENCY");
        }
        query.setDimension(dimension);
        return query;
    }

    private List<CreditCollectionCase> queryCases(CollectionPerformanceQueryBo query, String requiredGroup) {
        List<CreditCollectionCase> cases = caseMapper.selectList(Wrappers.<CreditCollectionCase>lambdaQuery()
            .eq(StringUtils.isNotBlank(query.getOwnerType()), CreditCollectionCase::getOwnerType,
                StringUtils.blankToDefault(query.getOwnerType(), "").trim().toUpperCase(Locale.ROOT))
            .orderByAsc(CreditCollectionCase::getCaseId));
        if (cases == null) {
            return List.of();
        }
        List<CreditCollectionCase> filtered = new ArrayList<>();
        for (CreditCollectionCase collectionCase : cases) {
            if (collectionCase == null || !inTimeRange(collectionCase, query)
                || !inAgingBucket(collectionCase, query.getAgingBucket())
                || !belongsToGroup(collectionCase, query.getDimension(), requiredGroup)) {
                continue;
            }
            filtered.add(collectionCase);
        }
        return filtered;
    }

    private boolean inTimeRange(CreditCollectionCase collectionCase, CollectionPerformanceQueryBo query) {
        LocalDateTime time = collectionCase.getAssignedTime() != null
            ? collectionCase.getAssignedTime() : collectionCase.getCreateTime();
        return time == null || !time.isBefore(query.getFromTime()) && !time.isAfter(query.getToTime());
    }

    private boolean inAgingBucket(CreditCollectionCase collectionCase, String agingBucket) {
        if (StringUtils.isBlank(agingBucket)) {
            return true;
        }
        int days = collectionCase.getOverdueDays() == null ? 0 : collectionCase.getOverdueDays();
        return switch (agingBucket.trim().toUpperCase(Locale.ROOT)) {
            case "M1" -> days >= 1 && days <= 30;
            case "M2" -> days >= 31 && days <= 60;
            case "M3" -> days >= 61 && days <= 90;
            case "M4", "M4+" -> days >= 91;
            default -> true;
        };
    }

    private String groupKey(CreditCollectionCase collectionCase, String dimension) {
        String ownerId = StringUtils.blankToDefault(collectionCase.getOwnerId(), "").trim();
        if (ownerId.isEmpty()) {
            return "";
        }
        String ownerType = StringUtils.blankToDefault(collectionCase.getOwnerType(), "INTERNAL")
            .trim().toUpperCase(Locale.ROOT);
        return switch (dimension) {
            case "AGENCY" -> "OUTSOURCED".equals(ownerType) ? ownerId : "";
            case "TEAM" -> "INTERNAL".equals(ownerType) ? teamOf(ownerId) : "";
            default -> "INTERNAL".equals(ownerType) ? ownerId : "";
        };
    }

    private boolean belongsToGroup(CreditCollectionCase collectionCase, String dimension, String requiredGroup) {
        if (StringUtils.isBlank(requiredGroup)) {
            return !groupKey(collectionCase, dimension).isEmpty();
        }
        // 非管理角色按负责人严格匹配，兼容以机构编码直接查询委外本人案件
        if (requiredGroup.equals(StringUtils.blankToDefault(collectionCase.getOwnerId(), "").trim())
            && ("AGENCY".equals(dimension) || "COLLECTOR".equals(dimension) || isOutsourced(collectionCase))) {
            return true;
        }
        return requiredGroup.equals(groupKey(collectionCase, dimension));
    }

    private boolean isOutsourced(CreditCollectionCase collectionCase) {
        return "OUTSOURCED".equalsIgnoreCase(StringUtils.blankToDefault(collectionCase.getOwnerType(), ""));
    }

    private String teamOf(String ownerId) {
        int colon = ownerId.indexOf(':');
        if (colon > 0) {
            return ownerId.substring(0, colon);
        }
        int slash = ownerId.indexOf('/');
        return slash > 0 ? ownerId.substring(0, slash) : ownerId;
    }

    private Map<Long, List<CollectionRecord>> recordsByLoan(List<CreditCollectionCase> cases,
                                                            CollectionPerformanceQueryBo query) {
        if (cases.isEmpty()) {
            return Map.of();
        }
        List<CollectionRecord> records = recordMapper.selectList(Wrappers.<CollectionRecord>lambdaQuery()
            .ge(CollectionRecord::getCreateTime, query.getFromTime())
            .le(CollectionRecord::getCreateTime, query.getToTime())
            .orderByAsc(CollectionRecord::getCreateTime)
            .orderByAsc(CollectionRecord::getRecordId));
        Map<Long, List<CollectionRecord>> result = new LinkedHashMap<>();
        if (records != null) {
            for (CollectionRecord record : records) {
                if (record != null && record.getLoanContractId() != null) {
                    result.computeIfAbsent(record.getLoanContractId(), key -> new ArrayList<>()).add(record);
                }
            }
        }
        return result;
    }

    private Map<Long, List<CreditCollectionPromise>> promisesByCase(List<CreditCollectionCase> cases,
                                                                    CollectionPerformanceQueryBo query) {
        if (cases.isEmpty()) {
            return Map.of();
        }
        List<CreditCollectionPromise> promises = promiseMapper.selectList(Wrappers.<CreditCollectionPromise>lambdaQuery()
            .ge(CreditCollectionPromise::getCreateTime, query.getFromTime().minusDays(90))
            .le(CreditCollectionPromise::getCreateTime, query.getToTime())
            .orderByAsc(CreditCollectionPromise::getPromiseId));
        Map<Long, List<CreditCollectionPromise>> result = new LinkedHashMap<>();
        if (promises != null) {
            for (CreditCollectionPromise promise : promises) {
                if (promise != null && promise.getCaseId() != null) {
                    result.computeIfAbsent(promise.getCaseId(), key -> new ArrayList<>()).add(promise);
                }
            }
        }
        return result;
    }

    private Map<Long, BigDecimal> repaidByLoan(List<CreditCollectionCase> cases, CollectionPerformanceQueryBo query) {
        if (cases.isEmpty()) {
            return Map.of();
        }
        List<RepayRecord> repayments = repayRecordMapper.selectList(Wrappers.<RepayRecord>lambdaQuery()
            .ge(RepayRecord::getRepayTime, query.getFromTime())
            .le(RepayRecord::getRepayTime, query.getToTime())
            .eq(RepayRecord::getBizStatus, "SUCCESS"));
        Map<Long, BigDecimal> result = new LinkedHashMap<>();
        if (repayments != null) {
            for (RepayRecord repayment : repayments) {
                if (repayment != null && repayment.getLoanContractId() != null && repayment.getAmount() != null) {
                    result.merge(repayment.getLoanContractId(), repayment.getAmount(), BigDecimal::add);
                }
            }
        }
        return result;
    }

    private Map<Long, CreditCollectionContactTask> latestTasks(List<CreditCollectionCase> cases) {
        if (cases.isEmpty()) {
            return Map.of();
        }
        List<CreditCollectionContactTask> tasks = contactTaskMapper.selectList(
            Wrappers.<CreditCollectionContactTask>lambdaQuery()
                .isNotNull(CreditCollectionContactTask::getCaseId)
                .orderByAsc(CreditCollectionContactTask::getTaskId));
        Map<Long, CreditCollectionContactTask> result = new LinkedHashMap<>();
        if (tasks != null) {
            for (CreditCollectionContactTask task : tasks) {
                if (task != null && task.getCaseId() != null) {
                    result.put(task.getCaseId(), task);
                }
            }
        }
        return result;
    }

    private CreditCollectionPromiseView promiseView(List<CreditCollectionPromise> promises) {
        if (promises == null || promises.isEmpty()) {
            return new CreditCollectionPromiseView(0, 0, 0);
        }
        int kept = 0;
        int broken = 0;
        for (CreditCollectionPromise promise : promises) {
            if ("KEPT".equals(promise.getPromiseStatus())) {
                kept++;
            } else if ("BROKEN".equals(promise.getPromiseStatus())) {
                broken++;
            }
        }
        return new CreditCollectionPromiseView(promises.size(), kept, broken);
    }

    private boolean isComplaint(CollectionRecord record) {
        if (record == null) {
            return false;
        }
        if ("COMPLAINT".equalsIgnoreCase(StringUtils.blankToDefault(record.getStructuredResult(), ""))) {
            return true;
        }
        return record.getStructuredPayload() != null
            && record.getStructuredPayload().contains("\"complaintFlag\":\"Y\"");
    }

    private String maskRef(String prefix, Long id) {
        if (id == null) {
            return "";
        }
        String raw = String.valueOf(id);
        String tail = raw.length() <= 4 ? raw : raw.substring(raw.length() - 4);
        return prefix + "***" + tail;
    }

    private String text(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private BigDecimal rate(long numerator, long denominator) {
        if (denominator <= 0) {
            return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(numerator).divide(BigDecimal.valueOf(denominator), 4, RoundingMode.HALF_UP);
    }

    private BigDecimal money(BigDecimal value) {
        return value == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
            : value.setScale(2, RoundingMode.HALF_UP);
    }

    private record CreditCollectionPromiseView(int total, int kept, int broken) {
    }

    private class PerformanceAccumulator {
        private final String dimension;
        private final String groupKey;
        private final String groupName;
        private String ownerType;
        private long caseCount;
        private long activeCaseCount;
        private long closedCaseCount;
        private long contactedCaseCount;
        private long complaintCaseCount;
        private long promisedCaseCount;
        private long promiseCount;
        private long keptPromiseCount;
        private long brokenPromiseCount;
        private BigDecimal overdueAmount = BigDecimal.ZERO;
        private BigDecimal recoveredAmount = BigDecimal.ZERO;
        private long durationSeconds;
        private long durationCount;

        private PerformanceAccumulator(String dimension, String groupKey, String groupName, String ownerType) {
            this.dimension = dimension;
            this.groupKey = groupKey;
            this.groupName = groupName;
            this.ownerType = ownerType;
        }

        private void add(CreditCollectionCase collectionCase, Map<Long, List<CollectionRecord>> recordsByLoan,
                         Map<Long, List<CreditCollectionPromise>> promisesByCase,
                         Map<Long, BigDecimal> repaidByLoan) {
            if (StringUtils.isBlank(ownerType)) {
                ownerType = collectionCase.getOwnerType();
            }
            caseCount++;
            if (CLOSED_STATUSES.contains(collectionCase.getCaseStatus())) {
                closedCaseCount++;
                if (collectionCase.getAssignedTime() != null && collectionCase.getClosedTime() != null) {
                    durationSeconds += Math.max(0, Duration.between(collectionCase.getAssignedTime(),
                        collectionCase.getClosedTime()).getSeconds());
                    durationCount++;
                }
            } else {
                activeCaseCount++;
            }
            List<CollectionRecord> records = recordsByLoan.getOrDefault(collectionCase.getLoanContractId(), List.of());
            if (!records.isEmpty()) {
                contactedCaseCount++;
            }
            if (records.stream().anyMatch(CreditCollectionPerformanceService.this::isComplaint)) {
                complaintCaseCount++;
            }
            CreditCollectionPromiseView promise = promiseView(promisesByCase.get(collectionCase.getCaseId()));
            if (promise.total() > 0) {
                promisedCaseCount++;
            }
            promiseCount += promise.total();
            keptPromiseCount += promise.kept();
            brokenPromiseCount += promise.broken();
            overdueAmount = overdueAmount.add(collectionCase.getOverdueAmount() == null
                ? BigDecimal.ZERO : collectionCase.getOverdueAmount());
            recoveredAmount = recoveredAmount.add(repaidByLoan.getOrDefault(collectionCase.getLoanContractId(),
                BigDecimal.ZERO));
        }

        private CollectionPerformanceVo toVo() {
            CollectionPerformanceVo vo = new CollectionPerformanceVo();
            vo.setDimension(dimension);
            vo.setGroupKey(groupKey);
            vo.setGroupName(groupName);
            vo.setOwnerType(ownerType);
            vo.setCaseCount(caseCount);
            vo.setActiveCaseCount(activeCaseCount);
            vo.setClosedCaseCount(closedCaseCount);
            vo.setContactedCaseCount(contactedCaseCount);
            vo.setComplaintCaseCount(complaintCaseCount);
            vo.setPromiseCount(promiseCount);
            vo.setKeptPromiseCount(keptPromiseCount);
            vo.setBrokenPromiseCount(brokenPromiseCount);
            vo.setContactRate(rate(contactedCaseCount, caseCount));
            vo.setPromiseRate(rate(promisedCaseCount, contactedCaseCount));
            vo.setKeptRate(rate(keptPromiseCount, promiseCount));
            vo.setMigrationRate(rate(brokenPromiseCount, promiseCount));
            vo.setComplaintRate(rate(complaintCaseCount, caseCount));
            vo.setOverdueAmount(money(overdueAmount));
            vo.setRecoveredAmount(money(recoveredAmount));
            vo.setRecoveryRate(overdueAmount.signum() == 0 ? BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP)
                : recoveredAmount.divide(overdueAmount, 4, RoundingMode.HALF_UP));
            vo.setAverageHandleHours(durationCount == 0 ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.valueOf(durationSeconds).divide(BigDecimal.valueOf(durationCount * 3600L), 2,
                RoundingMode.HALF_UP));
            return vo;
        }
    }
}

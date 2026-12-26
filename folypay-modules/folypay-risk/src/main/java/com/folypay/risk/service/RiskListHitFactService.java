package com.folypay.risk.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.domain.RiskListHitFact;
import com.folypay.risk.mapper.RiskListHitFactMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 名单原始命中事实写入与查询：不可变追加、幂等去重、区分当前逾期与正常结清，并按决策时点截断。
 */
@RequiredArgsConstructor
@Service
public class RiskListHitFactService {

    private static final Set<String> HIT_TYPES = Set.of(
        "QUERY", "APPLICATION", "DISBURSEMENT", "OVERDUE", "CURRENT_OVERDUE");

    private static final Set<String> HIT_STATUSES = Set.of(
        "ACTIVE", "RESOLVED", "NORMAL_SETTLED", "EXPIRED");

    private static final Set<String> SUBJECT_TYPES = Set.of(
        "CUSTOMER", "DEVICE", "PHONE", "IDENTITY", "ADDRESS", "BANK_ACCOUNT", "CONTACT", "STORE");

    private final RiskListHitFactMapper hitFactMapper;

    /**
     * 幂等保存名单命中原始事实；相同幂等键返回既有记录。
     */
    public RiskListHitFact record(RiskListHitFact fact) {
        validate(fact);
        RiskListHitFact existing = hitFactMapper.selectByIdempotencyKey(fact.getIdempotencyKey());
        if (existing != null) {
            return existing;
        }
        LocalDateTime now = LocalDateTime.now();
        if (fact.getHitFactId() == null) {
            fact.setHitFactId(IdWorker.getId());
        }
        fact.setSubjectType(fact.getSubjectType().trim().toUpperCase(Locale.ROOT));
        fact.setHitType(fact.getHitType().trim().toUpperCase(Locale.ROOT));
        fact.setHitStatus(StringUtils.isBlank(fact.getHitStatus()) ? "ACTIVE"
            : fact.getHitStatus().trim().toUpperCase(Locale.ROOT));
        if (fact.getAvailableTime() == null) {
            fact.setAvailableTime(fact.getHitTime());
        }
        if (fact.getOverdueDays() == null) {
            fact.setOverdueDays(0);
        }
        if (StringUtils.isBlank(fact.getCurrency())) {
            fact.setCurrency("MXN");
        }
        if (StringUtils.isBlank(fact.getDelFlag())) {
            fact.setDelFlag("0");
        }
        if (fact.getCreateTime() == null) {
            fact.setCreateTime(now);
        }
        fact.setUpdateTime(now);
        try {
            if (hitFactMapper.insert(fact) <= 0) {
                throw new ServiceException("名单命中事实保存失败");
            }
            return fact;
        } catch (DuplicateKeyException exception) {
            RiskListHitFact concurrent = hitFactMapper.selectByIdempotencyKey(fact.getIdempotencyKey());
            if (concurrent != null) {
                return concurrent;
            }
            throw new ServiceException("名单命中事实幂等键冲突", exception);
        }
    }

    /**
     * 查询主体在指定时点的全部命中事实（含正常结清等历史状态），按命中时间升序去重。
     */
    public List<RiskListHitFact> queryBySubject(String subjectType, String subjectHash, LocalDateTime asOf) {
        if (StringUtils.isBlank(subjectType) || StringUtils.isBlank(subjectHash)) {
            throw new ServiceException("名单命中事实缺少主体类型或主体哈希");
        }
        if (asOf == null) {
            throw new ServiceException("名单命中事实查询缺少时点");
        }
        String normalizedType = subjectType.trim().toUpperCase(Locale.ROOT);
        if (!SUBJECT_TYPES.contains(normalizedType)) {
            throw new ServiceException("不支持的名单主体类型: " + subjectType);
        }
        List<RiskListHitFact> rows = hitFactMapper.selectBySubjectUntil(normalizedType, subjectHash, asOf);
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        Map<String, RiskListHitFact> deduped = new LinkedHashMap<>();
        for (RiskListHitFact row : rows) {
            if (row == null || "1".equals(row.getDelFlag())) {
                continue;
            }
            if (row.getHitTime() == null || row.getHitTime().isAfter(asOf)) {
                continue;
            }
            if (row.getAvailableTime() != null && row.getAvailableTime().isAfter(asOf)) {
                continue;
            }
            String key = StringUtils.isNotBlank(row.getIdempotencyKey())
                ? row.getIdempotencyKey() : String.valueOf(row.getHitFactId());
            deduped.putIfAbsent(key, row);
        }
        List<RiskListHitFact> result = new ArrayList<>(deduped.values());
        result.sort(Comparator.comparing(RiskListHitFact::getHitTime)
            .thenComparing(row -> row.getHitFactId() == null ? Long.MAX_VALUE : row.getHitFactId()));
        return result;
    }

    /**
     * 查询主体在指定时点仍有效的负面逾期事实，正常结清或已解决事实不作为负面依据。
     */
    public List<RiskListHitFact> queryNegativeActive(String subjectType, String subjectHash, LocalDateTime asOf) {
        return queryBySubject(subjectType, subjectHash, asOf).stream()
            .filter(row -> "ACTIVE".equalsIgnoreCase(StringUtils.blankToDefault(row.getHitStatus(), "")))
            .filter(row -> "OVERDUE".equalsIgnoreCase(row.getHitType())
                || "CURRENT_OVERDUE".equalsIgnoreCase(row.getHitType()))
            .toList();
    }

    private void validate(RiskListHitFact fact) {
        if (fact == null) {
            throw new ServiceException("名单命中事实不能为空");
        }
        if (StringUtils.isBlank(fact.getSubjectType()) || StringUtils.isBlank(fact.getSubjectHash())) {
            throw new ServiceException("名单命中事实缺少主体类型或主体哈希");
        }
        String subjectType = fact.getSubjectType().trim().toUpperCase(Locale.ROOT);
        if (!SUBJECT_TYPES.contains(subjectType)) {
            throw new ServiceException("不支持的名单主体类型: " + fact.getSubjectType());
        }
        if (StringUtils.isBlank(fact.getHitType())) {
            throw new ServiceException("名单命中类型不能为空");
        }
        if (!HIT_TYPES.contains(fact.getHitType().trim().toUpperCase(Locale.ROOT))) {
            throw new ServiceException("不支持的名单命中类型: " + fact.getHitType());
        }
        String status = StringUtils.isBlank(fact.getHitStatus()) ? "ACTIVE"
            : fact.getHitStatus().trim().toUpperCase(Locale.ROOT);
        if (!HIT_STATUSES.contains(status)) {
            throw new ServiceException("不支持的名单命中状态: " + fact.getHitStatus());
        }
        if (fact.getHitTime() == null) {
            throw new ServiceException("名单命中时间不能为空");
        }
        if (fact.getAvailableTime() != null && fact.getAvailableTime().isBefore(fact.getHitTime())) {
            throw new ServiceException("名单命中可用时间不能早于命中时间");
        }
        if (StringUtils.isBlank(fact.getIdempotencyKey())) {
            throw new ServiceException("名单命中事实缺少幂等键");
        }
        if (fact.getOverdueDays() != null && fact.getOverdueDays() < 0) {
            throw new ServiceException("逾期天数不能为负数");
        }
    }
}

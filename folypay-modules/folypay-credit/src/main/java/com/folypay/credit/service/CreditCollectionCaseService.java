package com.folypay.credit.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.config.properties.CreditCollectionProperties;
import com.folypay.credit.domain.CreditCollectionAssignStrategy;
import com.folypay.credit.domain.CreditCollectionAssignment;
import com.folypay.credit.domain.CreditCollectionCase;
import com.folypay.credit.domain.bo.CreditCollectionAssignStrategyBo;
import com.folypay.credit.domain.vo.CreditCollectionCaseAssignResultVo;
import com.folypay.credit.mapper.CreditCollectionAssignStrategyMapper;
import com.folypay.credit.mapper.CreditCollectionAssignmentMapper;
import com.folypay.credit.mapper.CreditCollectionCaseMapper;
import com.folypay.risk.api.domain.RemoteRiskEventBo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 催收案件自动建案与版本化分案：逾期事件按策略条件、优先级和容量自动分派，
 * 重复事件幂等返回已有案件；满容量时按策略转派其它队列或保持待分配。
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class CreditCollectionCaseService {

    private static final Set<String> OWNER_TYPES = Set.of("INTERNAL", "OUTSOURCED");
    private static final Set<String> CLOSED_STATUSES = Set.of("CLOSED");

    private final CreditCollectionCaseMapper caseMapper;
    private final CreditCollectionAssignmentMapper assignmentMapper;
    private final CreditCollectionAssignStrategyMapper strategyMapper;
    private final JsonMapper jsonMapper;
    private final CreditCollectionProperties properties;

    /** 创建分案策略版本，初始为草稿待启用。 */
    @Transactional(rollbackFor = Exception.class)
    public CreditCollectionAssignStrategy saveStrategy(CreditCollectionAssignStrategyBo bo) {
        if (bo == null || StringUtils.isBlank(bo.getStrategyCode()) || StringUtils.isBlank(bo.getVersionNo())) {
            throw new ServiceException("分案策略编码和版本不能为空");
        }
        if (!isJsonObject(bo.getConditionJson())) {
            throw new ServiceException("分案条件必须为JSON对象");
        }
        String ownerType = StringUtils.isBlank(bo.getTargetOwnerType()) ? "INTERNAL"
            : bo.getTargetOwnerType().trim().toUpperCase(Locale.ROOT);
        if (!OWNER_TYPES.contains(ownerType)) {
            throw new ServiceException("分案目标类型仅支持INTERNAL或OUTSOURCED");
        }
        if ("OUTSOURCED".equals(ownerType)
            && (properties == null || !properties.isOutsourcingEnabled() || !properties.isOutsourcingApproved()
            || StringUtils.isBlank(properties.getApprovalReference()))) {
            throw new ServiceException("委外分案未取得已审批合规方案，不能配置委外目标");
        }
        String code = bo.getStrategyCode().trim();
        String versionNo = bo.getVersionNo().trim();
        if (strategyMapper.selectByCodeAndVersion(code, versionNo) != null) {
            throw new ServiceException("分案策略版本已存在: " + code + "/" + versionNo);
        }
        CreditCollectionAssignStrategy strategy = new CreditCollectionAssignStrategy();
        strategy.setStrategyId(IdWorker.getId());
        strategy.setStrategyCode(code);
        strategy.setStrategyName(StringUtils.isBlank(bo.getStrategyName()) ? code : bo.getStrategyName().trim());
        strategy.setVersionNo(versionNo);
        strategy.setConditionJson(bo.getConditionJson().trim());
        strategy.setTargetOwnerType(ownerType);
        strategy.setTargetQueueCode(StringUtils.blankToDefault(bo.getTargetQueueCode(), "").trim());
        strategy.setTargetOwnerId(StringUtils.blankToDefault(bo.getTargetOwnerId(), "").trim());
        strategy.setMaxCapacity(bo.getMaxCapacity() == null ? 0 : Math.max(0, bo.getMaxCapacity()));
        strategy.setPriority(bo.getPriority() == null ? 100 : bo.getPriority());
        strategy.setStrategyStatus("DRAFT");
        strategy.setRemark(StringUtils.blankToDefault(bo.getRemark(), ""));
        strategy.setDelFlag("0");
        if (strategyMapper.insert(strategy) <= 0) {
            throw new ServiceException("分案策略保存失败");
        }
        return strategy;
    }

    /** 启用策略版本，同编码旧生效版本归档并保留历史。 */
    @Transactional(rollbackFor = Exception.class)
    public CreditCollectionAssignStrategy activateStrategy(Long strategyId) {
        CreditCollectionAssignStrategy strategy = strategyId == null ? null : strategyMapper.selectById(strategyId);
        if (strategy == null) {
            throw new ServiceException("分案策略不存在: " + strategyId);
        }
        if (!"DRAFT".equals(strategy.getStrategyStatus()) && !"INACTIVE".equals(strategy.getStrategyStatus())) {
            throw new ServiceException("仅草稿或停用分案策略版本可以启用");
        }
        List<CreditCollectionAssignStrategy> active = strategyMapper.selectActive();
        if (active != null) {
            for (CreditCollectionAssignStrategy current : active) {
                if (strategy.getStrategyCode().equals(current.getStrategyCode())
                    && !strategy.getStrategyId().equals(current.getStrategyId())) {
                    current.setStrategyStatus("ARCHIVED");
                    current.setRemark(appendRemark(current.getRemark(), "supersededBy=" + strategy.getVersionNo()));
                    strategyMapper.updateById(current);
                }
            }
        }
        strategy.setStrategyStatus("ACTIVE");
        strategy.setEffectiveTime(LocalDateTime.now());
        if (strategyMapper.updateById(strategy) <= 0) {
            throw new ServiceException("分案策略启用失败");
        }
        return strategy;
    }

    /** 查询生效分案策略。 */
    public List<CreditCollectionAssignStrategy> listActiveStrategies() {
        List<CreditCollectionAssignStrategy> active = strategyMapper.selectActive();
        return active == null ? List.of() : active;
    }

    /** 查询案件当前及历史分派记录。 */
    public List<CreditCollectionAssignment> listAssignments(Long caseId) {
        List<CreditCollectionAssignment> assignments = assignmentMapper.selectByCaseId(caseId);
        return assignments == null ? List.of() : assignments;
    }

    /** 逾期事件自动建案并分派，重复事件返回已有案件不重复建案或分派。 */
    @Transactional(rollbackFor = Exception.class)
    public CreditCollectionCaseAssignResultVo handleOverdueEvent(RemoteRiskEventBo event) {
        CreditCollectionCaseAssignResultVo result = new CreditCollectionCaseAssignResultVo();
        if (event == null || !"OVERDUE".equalsIgnoreCase(StringUtils.blankToDefault(event.getEventType(), ""))) {
            result.setDuplicate(false);
            result.setAssigned(false);
            result.setResultCode("IGNORED");
            return result;
        }
        Long loanContractId = event.getLoanContractId();
        if (loanContractId == null) {
            throw new ServiceException("逾期事件缺少借据ID，无法建立催收案件");
        }
        CreditCollectionCase existing = caseMapper.selectActiveByLoanContract(loanContractId);
        if (existing != null) {
            result.setCollectionCase(existing);
            result.setDuplicate(true);
            result.setAssigned(StringUtils.isNotBlank(existing.getOwnerId()) || StringUtils.isNotBlank(existing.getQueueCode()));
            result.setResultCode("DUPLICATE");
            List<CreditCollectionAssignment> assignments = assignmentMapper.selectByCaseId(existing.getCaseId());
            if (assignments != null && !assignments.isEmpty()) {
                result.setAssignment(assignments.get(assignments.size() - 1));
            }
            return result;
        }
        Map<String, Object> snapshot = event.getContextSnapshot() == null ? Map.of() : event.getContextSnapshot();
        Map<String, Object> extensions = event.getExtensions() == null ? Map.of() : event.getExtensions();
        CaseContext context = caseContext(event, snapshot, extensions);
        LocalDateTime now = LocalDateTime.now();
        CreditCollectionCase collectionCase = buildCase(event, context, now);
        CreditCollectionAssignStrategy strategy = selectStrategy(context, null);
        if (strategy == null) {
            collectionCase.setCaseStatus("NEW");
            collectionCase.setQueueCode("UNASSIGNED");
            collectionCase.setOwnerId("");
            collectionCase.setOwnerType("");
            collectionCase.setPriority(0);
            collectionCase.setStrategyVersion("");
            collectionCase.setRemark("CAPACITY_FULL_OR_NO_STRATEGY");
            if (caseMapper.insert(collectionCase) <= 0) {
                throw new ServiceException("催收案件保存失败");
            }
            result.setCollectionCase(collectionCase);
            result.setAssigned(false);
            result.setDuplicate(false);
            result.setResultCode("UNASSIGNED");
            log.warn("credit collection case left unassigned due to no strategy or capacity, caseId={}",
                collectionCase.getCaseId());
            return result;
        }
        CreditCollectionAssignment assignment = assign(collectionCase, strategy, "AUTO", "", "", "", "", "SYSTEM", now);
        collectionCase.setCaseStatus("ASSIGNED");
        collectionCase.setQueueCode(strategy.getTargetQueueCode());
        collectionCase.setOwnerId(strategy.getTargetOwnerId());
        collectionCase.setOwnerType(strategy.getTargetOwnerType());
        collectionCase.setStrategyVersion(strategy.getVersionNo());
        collectionCase.setPriority(strategy.getPriority());
        collectionCase.setAssignedTime(now);
        collectionCase.setNextFollowTime(now.plusDays(1));
        if (caseMapper.insert(collectionCase) <= 0) {
            throw new ServiceException("催收案件保存失败");
        }
        if (assignmentMapper.insert(assignment) <= 0) {
            throw new ServiceException("催收分派记录保存失败");
        }
        result.setCollectionCase(collectionCase);
        result.setAssignment(assignment);
        result.setAssigned(true);
        result.setDuplicate(false);
        result.setResultCode("ASSIGNED");
        return result;
    }

    /** 对已有案件按当前策略和容量重新分派，记录重分配原因与策略版本。 */
    @Transactional(rollbackFor = Exception.class)
    public CreditCollectionCaseAssignResultVo reassign(Long caseId, String preferredOwnerId, String operator) {
        CreditCollectionCase collectionCase = caseId == null ? null : caseMapper.selectById(caseId);
        if (collectionCase == null) {
            throw new ServiceException("催收案件不存在: " + caseId);
        }
        if (CLOSED_STATUSES.contains(collectionCase.getCaseStatus())) {
            throw new ServiceException("已结案案件不能重新分派");
        }
        CaseContext context = new CaseContext(collectionCase.getProductId(),
            collectionCase.getOverdueDays() == null ? 0 : collectionCase.getOverdueDays(),
            collectionCase.getOverdueAmount() == null ? BigDecimal.ZERO : collectionCase.getOverdueAmount(),
            collectionCase.getRemainingPeriods() == null ? 0 : collectionCase.getRemainingPeriods(),
            StringUtils.blankToDefault(collectionCase.getRegionCode(), ""),
            StringUtils.blankToDefault(collectionCase.getRiskLevel(), ""),
            collectionCase.getBehaviorScore(),
            StringUtils.blankToDefault(collectionCase.getChannel(), ""), "");
        CreditCollectionAssignStrategy strategy = selectStrategy(context, preferredOwnerId);
        LocalDateTime now = LocalDateTime.now();
        String fromOwner = StringUtils.blankToDefault(collectionCase.getOwnerId(), "");
        String fromQueue = StringUtils.blankToDefault(collectionCase.getQueueCode(), "");
        CreditCollectionCaseAssignResultVo result = new CreditCollectionCaseAssignResultVo();
        result.setCollectionCase(collectionCase);
        result.setDuplicate(false);
        if (strategy == null) {
            collectionCase.setCaseStatus("NEW");
            collectionCase.setQueueCode("UNASSIGNED");
            collectionCase.setOwnerId("");
            collectionCase.setOwnerType("");
            collectionCase.setAssignedTime(null);
            collectionCase.setRemark(appendRemark(collectionCase.getRemark(), "reassignNoCapacity"));
            caseMapper.updateById(collectionCase);
            CreditCollectionAssignment assignment = new CreditCollectionAssignment();
            assignment.setAssignmentId(IdWorker.getId());
            assignment.setCaseId(collectionCase.getCaseId());
            assignment.setAssignmentType("REASSIGN");
            assignment.setFromOwnerId(fromOwner);
            assignment.setFromQueueCode(fromQueue);
            assignment.setToOwnerId("");
            assignment.setToQueueCode("UNASSIGNED");
            assignment.setToOwnerType("");
            assignment.setStrategyVersion(collectionCase.getStrategyVersion());
            assignment.setReasonCode("NETWORK_CAPACITY_FULL");
            assignment.setReason("no strategy capacity available");
            assignment.setAssignedBy(StringUtils.blankToDefault(operator, "SYSTEM"));
            assignment.setAssignedTime(now);
            assignment.setReceiptNo("ASG-" + IdWorker.getId());
            assignment.setRemark("");
            assignment.setDelFlag("0");
            assignmentMapper.insert(assignment);
            result.setAssignment(assignment);
            result.setAssigned(false);
            result.setResultCode("UNASSIGNED");
            return result;
        }
        CreditCollectionAssignment assignment = assign(collectionCase, strategy, "REASSIGN",
            fromOwner, fromQueue, collectionCase.getStrategyVersion(), operator, StringUtils.blankToDefault(operator, "SYSTEM"), now);
        collectionCase.setCaseStatus("ASSIGNED");
        collectionCase.setQueueCode(strategy.getTargetQueueCode());
        collectionCase.setOwnerId(strategy.getTargetOwnerId());
        collectionCase.setOwnerType(strategy.getTargetOwnerType());
        collectionCase.setStrategyVersion(strategy.getVersionNo());
        collectionCase.setPriority(strategy.getPriority());
        collectionCase.setAssignedTime(now);
        collectionCase.setNextFollowTime(now.plusDays(1));
        collectionCase.setRemark(appendRemark(collectionCase.getRemark(), "reassignedBy="
            + StringUtils.blankToDefault(operator, "SYSTEM")));
        caseMapper.updateById(collectionCase);
        assignmentMapper.insert(assignment);
        result.setAssignment(assignment);
        result.setAssigned(true);
        result.setResultCode("REASSIGNED");
        return result;
    }

    private CreditCollectionAssignment assign(CreditCollectionCase collectionCase,
                                              CreditCollectionAssignStrategy strategy, String type,
                                              String fromOwner, String fromQueue, String previousVersion,
                                              String reasonSuffix, String operator, LocalDateTime now) {
        CreditCollectionAssignment assignment = new CreditCollectionAssignment();
        assignment.setAssignmentId(IdWorker.getId());
        assignment.setCaseId(collectionCase.getCaseId());
        assignment.setAssignmentType(type);
        assignment.setFromOwnerId(StringUtils.blankToDefault(fromOwner, ""));
        assignment.setFromQueueCode(StringUtils.blankToDefault(fromQueue, ""));
        assignment.setToOwnerId(StringUtils.blankToDefault(strategy.getTargetOwnerId(), ""));
        assignment.setToQueueCode(StringUtils.blankToDefault(strategy.getTargetQueueCode(), ""));
        assignment.setToOwnerType(strategy.getTargetOwnerType());
        assignment.setStrategyVersion(strategy.getVersionNo());
        assignment.setReasonCode("AUTO".equals(type) ? "AUTO_MATCH" : "REASSIGN_MATCH");
        assignment.setReason("strategyCode=" + strategy.getStrategyCode() + ";version=" + strategy.getVersionNo()
            + (StringUtils.isBlank(previousVersion) ? "" : ";previousVersion=" + previousVersion)
            + (StringUtils.isBlank(reasonSuffix) ? "" : ";" + reasonSuffix));
        assignment.setAssignedBy(operator);
        assignment.setAssignedTime(now);
        assignment.setReceiptNo("ASG-" + assignment.getAssignmentId());
        assignment.setRemark("");
        assignment.setDelFlag("0");
        return assignment;
    }

    private CreditCollectionCase buildCase(RemoteRiskEventBo event, CaseContext context, LocalDateTime now) {
        CreditCollectionCase collectionCase = new CreditCollectionCase();
        long id = IdWorker.getId();
        collectionCase.setCaseId(id);
        collectionCase.setCaseNo("CC-" + id);
        collectionCase.setLoanContractId(event.getLoanContractId());
        collectionCase.setCustomerId(event.getCustomerId());
        collectionCase.setApplyId("APPLY".equalsIgnoreCase(StringUtils.blankToDefault(event.getBizType(), ""))
            ? event.getBizId() : null);
        collectionCase.setProductId(event.getProductId());
        collectionCase.setOverdueDays(context.overdueDays());
        collectionCase.setOverdueAmount(context.overdueAmount());
        collectionCase.setRemainingPeriods(context.remainingPeriods());
        collectionCase.setRegionCode(context.regionCode());
        collectionCase.setRiskLevel(context.riskLevel());
        collectionCase.setBehaviorScore(context.behaviorScore());
        collectionCase.setChannel(context.channel());
        collectionCase.setCaseStatus("NEW");
        collectionCase.setPriority(0);
        collectionCase.setStrategyVersion("");
        collectionCase.setQueueCode("");
        collectionCase.setOwnerId("");
        collectionCase.setOwnerType("");
        collectionCase.setVersion(0);
        collectionCase.setRemark("");
        collectionCase.setDelFlag("0");
        return collectionCase;
    }

    private CaseContext caseContext(RemoteRiskEventBo event, Map<String, Object> snapshot, Map<String, Object> extensions) {
        int overdueDays = intValue(snapshot.get("overdueDays"), 0);
        BigDecimal overdueAmount = decimalValue(snapshot.get("remainAmount"), snapshot.get("overdueAmount"));
        int remainingPeriods = intValue(snapshot.get("remainingPeriods"), intValue(snapshot.get("remaining_periods"), 0));
        String region = firstText(snapshot.get("regionCode"), snapshot.get("region"), extensions.get("regionCode"));
        String riskLevel = firstText(snapshot.get("riskLevel"), snapshot.get("risk_level"),
            extensions.get("riskLevel"), event.getEventType());
        BigDecimal behaviorScore = decimalValue(snapshot.get("behaviorScore"), snapshot.get("behavior_score"),
            extensions.get("behaviorScore"));
        String channel = firstText(snapshot.get("channel"), extensions.get("channel"));
        String group = firstText(snapshot.get("customerGroup"), extensions.get("customerGroup"));
        return new CaseContext(event.getProductId(), overdueDays, overdueAmount, remainingPeriods, region,
            riskLevel, behaviorScore, channel, group);
    }

    private CreditCollectionAssignStrategy selectStrategy(CaseContext context, String preferredOwnerId) {
        List<CreditCollectionAssignStrategy> strategies = strategyMapper.selectActive();
        if (strategies == null || strategies.isEmpty()) {
            return null;
        }
        CreditCollectionAssignStrategy fallback = null;
        for (CreditCollectionAssignStrategy strategy : strategies) {
            if (StringUtils.isNotBlank(preferredOwnerId)
                && !preferredOwnerId.equals(strategy.getTargetOwnerId())) {
                continue;
            }
            if (!matches(strategy.getConditionJson(), context)) {
                continue;
            }
            if (hasCapacity(strategy)) {
                return strategy;
            }
            if (fallback == null) {
                fallback = strategy;
            }
        }
        if (fallback != null) {
            log.warn("credit collection target capacity full, strategyId={}, targetOwner={}, queue={}",
                fallback.getStrategyId(), fallback.getTargetOwnerId(), fallback.getTargetQueueCode());
        }
        return null;
    }

    private boolean hasCapacity(CreditCollectionAssignStrategy strategy) {
        String ownerId = StringUtils.blankToDefault(strategy.getTargetOwnerId(), "").trim();
        String queueCode = StringUtils.blankToDefault(strategy.getTargetQueueCode(), "").trim();
        int configured = strategy.getMaxCapacity() == null ? 0 : strategy.getMaxCapacity();
        if (!ownerId.isEmpty()) {
            int capacity = configured > 0 ? configured
                : properties == null ? 0 : properties.getMaxCasesPerCollector();
            if (capacity > 0 && caseMapper.countActiveByOwner(ownerId) >= capacity) {
                return false;
            }
        }
        if (!queueCode.isEmpty() && configured > 0 && caseMapper.countActiveByQueue(queueCode) >= configured) {
            return false;
        }
        return true;
    }

    private boolean matches(String conditionJson, CaseContext context) {
        if (StringUtils.isBlank(conditionJson)) {
            return true;
        }
        Map<String, Object> condition = parseCondition(conditionJson);
        if (!anyMatches(condition, List.of("productIds", "products", "productCodes"), context.productId() == null
            ? "" : String.valueOf(context.productId()))) {
            return false;
        }
        if (!anyMatches(condition, List.of("regions", "regionCodes"), context.regionCode())) {
            return false;
        }
        if (!anyMatches(condition, List.of("riskLevels"), context.riskLevel())) {
            return false;
        }
        if (!anyMatches(condition, List.of("channels"), context.channel())) {
            return false;
        }
        if (!anyMatches(condition, List.of("customerGroups", "groups"), context.customerGroup())) {
            return false;
        }
        if (!rangeMatches(condition, "minOverdueDays", "maxOverdueDays", BigDecimal.valueOf(context.overdueDays()))) {
            return false;
        }
        if (!rangeMatches(condition, "minOverdueAmount", "maxOverdueAmount", context.overdueAmount())) {
            return false;
        }
        if (!rangeMatches(condition, "minRemainingPeriods", "maxRemainingPeriods",
            BigDecimal.valueOf(context.remainingPeriods()))) {
            return false;
        }
        return rangeMatches(condition, "minBehaviorScore", "maxBehaviorScore", context.behaviorScore());
    }

    private boolean anyMatches(Map<String, Object> condition, List<String> keys, String actual) {
        Object configured = firstPresent(condition, keys);
        if (configured == null) {
            return true;
        }
        if (configured instanceof List<?> list) {
            if (list.isEmpty()) {
                return true;
            }
            for (Object item : list) {
                if (item != null && item.toString().trim().equalsIgnoreCase(StringUtils.blankToDefault(actual, ""))) {
                    return true;
                }
            }
            return false;
        }
        String text = configured.toString().trim();
        return "*".equals(text) || text.isEmpty()
            || text.equalsIgnoreCase(StringUtils.blankToDefault(actual, ""));
    }

    private boolean rangeMatches(Map<String, Object> condition, String minKey, String maxKey, BigDecimal actual) {
        BigDecimal min = decimalValue(condition.get(minKey));
        BigDecimal max = decimalValue(condition.get(maxKey));
        BigDecimal value = actual == null ? BigDecimal.ZERO : actual;
        if (min != null && value.compareTo(min) < 0) {
            return false;
        }
        return max == null || value.compareTo(max) <= 0;
    }

    private Object firstPresent(Map<String, Object> map, List<String> keys) {
        for (String key : keys) {
            if (map.containsKey(key) && map.get(key) != null) {
                return map.get(key);
            }
        }
        return null;
    }

    private Map<String, Object> parseCondition(String conditionJson) {
        try {
            return jsonMapper.readValue(conditionJson, Map.class);
        } catch (RuntimeException exception) {
            throw new ServiceException("分案条件JSON不合法", exception);
        }
    }

    private boolean isJsonObject(String value) {
        if (StringUtils.isBlank(value)) {
            return false;
        }
        try {
            Object parsed = jsonMapper.readValue(value, Object.class);
            return parsed instanceof Map<?, ?>;
        } catch (RuntimeException exception) {
            return false;
        }
    }

    private int intValue(Object value, int defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        try {
            return Integer.parseInt(value.toString().trim());
        } catch (NumberFormatException exception) {
            return defaultValue;
        }
    }

    private BigDecimal decimalValue(Object... values) {
        for (Object value : values) {
            if (value == null || StringUtils.isBlank(value.toString())) {
                continue;
            }
            if (value instanceof BigDecimal decimal) {
                return decimal;
            }
            if (value instanceof Number number) {
                return new BigDecimal(number.toString());
            }
            try {
                return new BigDecimal(value.toString().trim());
            } catch (NumberFormatException ignored) {
                // 尝试下一个候选值
            }
        }
        return null;
    }

    private String firstText(Object... values) {
        for (Object value : values) {
            if (value != null && StringUtils.isNotBlank(value.toString())) {
                return value.toString().trim();
            }
        }
        return "";
    }

    private String appendRemark(String current, String addition) {
        String base = StringUtils.blankToDefault(current, "");
        String joined = base.isEmpty() ? addition : base + ";" + addition;
        return joined.length() <= 500 ? joined : joined.substring(0, 500);
    }

    private record CaseContext(Long productId, int overdueDays, BigDecimal overdueAmount, int remainingPeriods,
                               String regionCode, String riskLevel, BigDecimal behaviorScore, String channel,
                               String customerGroup) {
    }
}

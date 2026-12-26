package com.folypay.risk.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.api.domain.RemoteRiskEventBo;
import com.folypay.risk.config.properties.RiskPostloanProperties;
import com.folypay.risk.domain.RiskBehaviorView;
import com.folypay.risk.domain.RiskEvent;
import com.folypay.risk.domain.RiskPostloanStrategy;
import com.folypay.risk.domain.RiskPostloanStrategyDiff;
import com.folypay.risk.domain.RiskPostloanStrategyVersion;
import com.folypay.risk.domain.bo.PostloanStrategyVersionBo;
import com.folypay.risk.domain.vo.PostloanStrategyVersionVo;
import com.folypay.risk.event.PostloanStrategy;
import com.folypay.risk.mapper.RiskPostloanStrategyDiffMapper;
import com.folypay.risk.mapper.RiskPostloanStrategyMapper;
import com.folypay.risk.mapper.RiskPostloanStrategyVersionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 数据库版本化贷后策略：按产品、逾期阶段、客群与行为评分路由冠军版本，
 * 支持审批、发布、回滚，以及影子/灰度候选版本评估并保留差异证据。
 */
@RequiredArgsConstructor
@Service
public class PostloanStrategyService {

    private static final Set<String> RELEASE_MODES = Set.of("CHAMPION", "SHADOW", "GRAY");
    private static final String LEGACY_VERSION = "POSTLOAN_V1";

    private final RiskPostloanStrategyMapper strategyMapper;
    private final RiskPostloanStrategyVersionMapper versionMapper;
    private final RiskPostloanStrategyDiffMapper diffMapper;
    private final JsonMapper jsonMapper;
    private final RiskPostloanProperties properties;

    /** 创建新贷后策略版本并提交审批。 */
    @Transactional(rollbackFor = Exception.class)
    public PostloanStrategyVersionVo createVersion(PostloanStrategyVersionBo bo) {
        if (bo == null || StringUtils.isBlank(bo.getStrategyCode()) || StringUtils.isBlank(bo.getVersionNo())) {
            throw new ServiceException("贷后策略编码与版本号不能为空");
        }
        String code = bo.getStrategyCode().trim();
        String versionNo = bo.getVersionNo().trim();
        String mode = normalizeMode(bo.getReleaseMode());
        BigDecimal gray = normalizeGray(mode, bo.getGrayPercentage());
        String stage = StringUtils.isBlank(bo.getOverdueStage()) ? "ALL" : bo.getOverdueStage().trim().toUpperCase(Locale.ROOT);
        validateStage(stage);
        if (bo.getMinBehaviorScore() != null && bo.getMaxBehaviorScore() != null
            && bo.getMinBehaviorScore().compareTo(bo.getMaxBehaviorScore()) > 0) {
            throw new ServiceException("行为评分下限不能高于上限");
        }
        if (!isJsonObject(bo.getDefinitionJson())) {
            throw new ServiceException("贷后策略定义必须为JSON对象");
        }
        RiskPostloanStrategy strategy = strategyMapper.selectByCode(code);
        if (strategy == null) {
            strategy = new RiskPostloanStrategy();
            strategy.setStrategyId(IdWorker.getId());
            strategy.setStrategyCode(code);
            strategy.setStrategyName(StringUtils.isBlank(bo.getStrategyName()) ? code : bo.getStrategyName().trim());
            strategy.setStatus("ACTIVE");
            strategy.setDescription("");
            strategy.setRemark("");
            strategy.setDelFlag("0");
            if (strategyMapper.insert(strategy) <= 0) {
                throw new ServiceException("贷后策略保存失败");
            }
        }
        if (versionMapper.selectByStrategyAndVersion(strategy.getStrategyId(), versionNo) != null) {
            throw new ServiceException("贷后策略版本已存在: " + code + "/" + versionNo);
        }
        RiskPostloanStrategyVersion version = new RiskPostloanStrategyVersion();
        long id = IdWorker.getId();
        version.setVersionId(id);
        version.setStrategyId(strategy.getStrategyId());
        version.setVersionNo(versionNo);
        version.setReleaseMode(mode);
        version.setGrayPercentage(gray);
        version.setProductCode(defaultStar(bo.getProductCode()));
        version.setOverdueStage(stage);
        version.setCustomerGroup(defaultStar(bo.getCustomerGroup()));
        version.setMinBehaviorScore(bo.getMinBehaviorScore());
        version.setMaxBehaviorScore(bo.getMaxBehaviorScore());
        version.setDefinitionJson(bo.getDefinitionJson().trim());
        version.setVersionStatus("PENDING_APPROVAL");
        version.setArtifactHash(artifactHash(version));
        version.setSubmittedBy(StringUtils.blankToDefault(bo.getSubmittedBy(), ""));
        version.setApprovedBy("");
        version.setApprovalOpinion("");
        version.setEffectiveTime(bo.getEffectiveTime() == null ? LocalDateTime.now() : bo.getEffectiveTime());
        if (bo.getExpireTime() != null && !bo.getExpireTime().isAfter(version.getEffectiveTime())) {
            throw new ServiceException("贷后策略失效时间必须晚于生效时间");
        }
        version.setExpireTime(bo.getExpireTime());
        version.setPreviousVersionId(strategy.getCurrentVersionId());
        version.setPriority(bo.getPriority() == null ? 100 : bo.getPriority());
        version.setRemark(StringUtils.blankToDefault(bo.getRemark(), ""));
        version.setDelFlag("0");
        if (versionMapper.insert(version) <= 0) {
            throw new ServiceException("贷后策略版本保存失败: " + versionNo);
        }
        return toVo(version, strategy);
    }

    /** 审批通过待审批的贷后策略版本，提交人不得自审。 */
    @Transactional(rollbackFor = Exception.class)
    public PostloanStrategyVersionVo approve(Long versionId, String approver, String opinion) {
        if (StringUtils.isBlank(approver)) {
            throw new ServiceException("贷后策略审批人不能为空");
        }
        RiskPostloanStrategyVersion version = requiredVersion(versionId);
        if (!"PENDING_APPROVAL".equals(version.getVersionStatus())) {
            throw new ServiceException("仅待审批的贷后策略版本可以审批");
        }
        String normalized = approver.trim();
        if (StringUtils.isNotBlank(version.getSubmittedBy()) && version.getSubmittedBy().trim().equals(normalized)) {
            throw new ServiceException("贷后策略提交人不能审批自己提交的版本");
        }
        version.setVersionStatus("APPROVED");
        version.setApprovedBy(normalized);
        version.setApprovedTime(LocalDateTime.now());
        version.setApprovalOpinion(StringUtils.blankToDefault(opinion, ""));
        if (versionMapper.updateById(version) <= 0) {
            throw new ServiceException("贷后策略版本审批保存失败");
        }
        return toVo(version, strategyMapper.selectById(version.getStrategyId()));
    }

    /** 驳回待审批版本。 */
    @Transactional(rollbackFor = Exception.class)
    public PostloanStrategyVersionVo reject(Long versionId, String approver, String opinion) {
        RiskPostloanStrategyVersion version = requiredVersion(versionId);
        if (!"PENDING_APPROVAL".equals(version.getVersionStatus())) {
            throw new ServiceException("仅待审批的贷后策略版本可以驳回");
        }
        version.setVersionStatus("REJECTED");
        version.setApprovedBy(StringUtils.blankToDefault(approver, ""));
        version.setApprovedTime(LocalDateTime.now());
        version.setApprovalOpinion(StringUtils.blankToDefault(opinion, ""));
        versionMapper.updateById(version);
        return toVo(version, strategyMapper.selectById(version.getStrategyId()));
    }

    /** 激活已批准版本；冠军版本替换原冠军，影子/灰度版本不改变冠军指针。 */
    @Transactional(rollbackFor = Exception.class)
    public PostloanStrategyVersionVo activate(Long versionId, LocalDateTime activationTime) {
        RiskPostloanStrategyVersion version = requiredVersion(versionId);
        if (!"APPROVED".equals(version.getVersionStatus())) {
            throw new ServiceException("仅已批准的贷后策略版本可以激活");
        }
        LocalDateTime now = activationTime == null ? LocalDateTime.now() : activationTime;
        if (version.getEffectiveTime() != null && now.isBefore(version.getEffectiveTime())) {
            throw new ServiceException("贷后策略版本未到生效时间");
        }
        if (version.getExpireTime() != null && !now.isBefore(version.getExpireTime())) {
            throw new ServiceException("贷后策略版本已过失效时间");
        }
        RiskPostloanStrategy strategy = strategyMapper.selectById(version.getStrategyId());
        if (strategy == null) {
            throw new ServiceException("贷后策略不存在: " + version.getStrategyId());
        }
        if ("CHAMPION".equals(version.getReleaseMode())) {
            List<RiskPostloanStrategyVersion> published = versionMapper.selectList(
                QueryBuilder.lambda(RiskPostloanStrategyVersion.class)
                    .eq(RiskPostloanStrategyVersion::getStrategyId, strategy.getStrategyId())
                    .eq(RiskPostloanStrategyVersion::getVersionStatus, "PUBLISHED")
                    .eq(RiskPostloanStrategyVersion::getReleaseMode, "CHAMPION")
                    .build());
            if (published != null) {
                for (RiskPostloanStrategyVersion current : published) {
                    if (!Objects.equals(current.getVersionId(), version.getVersionId())) {
                        current.setVersionStatus("ARCHIVED");
                        current.setRemark(appendRemark(current.getRemark(), "supersededBy=" + version.getVersionNo()));
                        versionMapper.updateById(current);
                        version.setPreviousVersionId(current.getVersionId());
                    }
                }
            }
            strategy.setCurrentVersionId(version.getVersionId());
            strategyMapper.updateById(strategy);
        }
        version.setVersionStatus("PUBLISHED");
        version.setEffectiveTime(version.getEffectiveTime() == null ? now : version.getEffectiveTime());
        if (versionMapper.updateById(version) <= 0) {
            throw new ServiceException("贷后策略版本激活失败");
        }
        return toVo(version, strategy);
    }

    /** 回滚到历史有效冠军版本，保留被回滚版本及所有历史版本证据。 */
    @Transactional(rollbackFor = Exception.class)
    public PostloanStrategyVersionVo rollback(Long targetVersionId, String operator) {
        RiskPostloanStrategyVersion target = requiredVersion(targetVersionId);
        RiskPostloanStrategy strategy = strategyMapper.selectById(target.getStrategyId());
        if (strategy == null) {
            throw new ServiceException("贷后策略不存在: " + target.getStrategyId());
        }
        if (!Set.of("PUBLISHED", "ARCHIVED", "ROLLED_BACK").contains(target.getVersionStatus())) {
            throw new ServiceException("仅已发布或历史归档的贷后策略版本可以回滚");
        }
        List<RiskPostloanStrategyVersion> published = versionMapper.selectList(
            QueryBuilder.lambda(RiskPostloanStrategyVersion.class)
                .eq(RiskPostloanStrategyVersion::getStrategyId, strategy.getStrategyId())
                .eq(RiskPostloanStrategyVersion::getVersionStatus, "PUBLISHED")
                .eq(RiskPostloanStrategyVersion::getReleaseMode, "CHAMPION")
                .build());
        LocalDateTime now = LocalDateTime.now();
        if (published != null) {
            for (RiskPostloanStrategyVersion current : published) {
                if (!Objects.equals(current.getVersionId(), target.getVersionId())) {
                    current.setVersionStatus("ROLLED_BACK");
                    current.setRemark(appendRemark(current.getRemark(),
                        "rolledBackTo=" + target.getVersionNo() + ";operator=" + StringUtils.blankToDefault(operator, "")));
                    versionMapper.updateById(current);
                }
            }
        }
        target.setVersionStatus("PUBLISHED");
        target.setReleaseMode("CHAMPION");
        target.setEffectiveTime(now);
        target.setRemark(appendRemark(target.getRemark(),
            "rollbackBy=" + StringUtils.blankToDefault(operator, "") + ";time=" + now));
        if (versionMapper.updateById(target) <= 0) {
            throw new ServiceException("贷后策略回滚保存失败");
        }
        strategy.setCurrentVersionId(target.getVersionId());
        strategyMapper.updateById(strategy);
        return toVo(target, strategy);
    }

    /** 查询策略版本列表。 */
    public List<PostloanStrategyVersionVo> listVersions(String strategyCode) {
        RiskPostloanStrategy strategy = StringUtils.isBlank(strategyCode) ? null : strategyMapper.selectByCode(strategyCode.trim());
        if (strategy == null) {
            return List.of();
        }
        List<RiskPostloanStrategyVersion> versions = versionMapper.selectList(
            QueryBuilder.lambda(RiskPostloanStrategyVersion.class)
                .eq(RiskPostloanStrategyVersion::getStrategyId, strategy.getStrategyId())
                .orderByDesc(RiskPostloanStrategyVersion::getEffectiveTime)
                .orderByDesc(RiskPostloanStrategyVersion::getVersionId)
                .build());
        if (versions == null) {
            return List.of();
        }
        return versions.stream().map(version -> toVo(version, strategy)).toList();
    }

    /** 查询候选版本差异证据。 */
    public List<RiskPostloanStrategyDiff> listDiffs(Long candidateVersionId) {
        if (candidateVersionId == null || diffMapper == null) {
            return List.of();
        }
        List<RiskPostloanStrategyDiff> diffs = diffMapper.selectList(QueryBuilder.lambda(RiskPostloanStrategyDiff.class)
            .eq(RiskPostloanStrategyDiff::getCandidateVersionId, candidateVersionId)
            .orderByDesc(RiskPostloanStrategyDiff::getCreateTime)
            .build());
        return diffs == null ? List.of() : diffs;
    }

    /** 评估事件并路由贷后策略；未启用配置化策略时返回固定兼容策略且不落库。 */
    public PostloanStrategyDecision assess(RiskEvent event, RiskBehaviorView view) {
        if (properties == null || !properties.isConfigurableStrategyEnabled()) {
            PostloanStrategy.Assessment legacy = new PostloanStrategy().assess(event, view);
            return new PostloanStrategyDecision(null, null, null, null, LEGACY_VERSION, "LEGACY", legacy,
                List.of(), true, null, null, null, false);
        }
        List<RiskPostloanStrategyVersion> published = versionMapper.selectPublished();
        if (published == null || published.isEmpty()) {
            throw new ServiceException("未找到已发布的贷后策略版本");
        }
        RouteContext context = routeContext(event, view);
        List<MatchedVersion> matching = new ArrayList<>();
        Map<Long, RiskPostloanStrategy> strategies = new LinkedHashMap<>();
        for (RiskPostloanStrategyVersion version : published) {
            if (!matches(version, context)) {
                continue;
            }
            RiskPostloanStrategy strategy = strategies.computeIfAbsent(version.getStrategyId(),
                strategyMapper::selectById);
            if (strategy == null) {
                continue;
            }
            matching.add(new MatchedVersion(version, strategy));
        }
        MatchedVersion champion = firstMatching(matching, "CHAMPION");
        if (champion == null) {
            throw new ServiceException("未找到匹配的已发布贷后策略: product=" + context.productCode()
                + ",stage=" + context.overdueStage() + ",group=" + context.customerGroup());
        }
        Evaluation championEval = evaluate(champion.version(), champion.strategy(), event, view, context);
        Long championVersionId = champion.version().getVersionId();
        MatchedVersion shadow = firstMatching(matching, "SHADOW");
        if (shadow != null && !Objects.equals(shadow.version().getVersionId(), championVersionId)) {
            Evaluation shadowEval = evaluate(shadow.version(), shadow.strategy(), event, view, context);
            recordDiff(event, champion.version(), shadow.version(), "SHADOW", "N", championEval, shadowEval);
        }
        MatchedVersion gray = firstMatching(matching, "GRAY");
        Evaluation effective = championEval;
        Long appliedVersionId = championVersionId;
        String appliedVersionNo = champion.version().getVersionNo();
        String appliedMode = "CHAMPION";
        boolean grayApplied = false;
        if (gray != null && !Objects.equals(gray.version().getVersionId(), championVersionId)
            && grayHit(gray.version(), event)) {
            Evaluation grayEval = evaluate(gray.version(), gray.strategy(), event, view, context);
            recordDiff(event, champion.version(), gray.version(), "GRAY", "Y", championEval, grayEval);
            effective = grayEval;
            appliedVersionId = gray.version().getVersionId();
            appliedVersionNo = gray.version().getVersionNo();
            appliedMode = "GRAY";
            grayApplied = true;
        }
        return new PostloanStrategyDecision(champion.strategy().getStrategyId(), championVersionId,
            appliedVersionId, appliedVersionNo, appliedVersionNo, appliedMode, effective.assessment(),
            effective.actionTypes(), false, shadow == null ? null : shadow.version().getVersionId(),
            gray == null ? null : gray.version().getVersionId(), champion.version().getVersionNo(), grayApplied);
    }

    private MatchedVersion firstMatching(List<MatchedVersion> matching, String mode) {
        return matching.stream().filter(item -> mode.equals(item.version().getReleaseMode()))
            .findFirst().orElse(null);
    }

    private Evaluation evaluate(RiskPostloanStrategyVersion version, RiskPostloanStrategy strategy,
                                RiskEvent event, RiskBehaviorView view, RouteContext context) {
        Map<String, Object> definition = parseDefinition(version.getDefinitionJson());
        BigDecimal behaviorScore = context.behaviorScore().setScale(2, RoundingMode.HALF_UP);
        int risk = BigDecimal.valueOf(1000).subtract(behaviorScore).intValue();
        if ("OVERDUE".equals(event.getEventType())) {
            risk += intValue(definition.get("overdueRiskDelta"), 50);
        }
        boolean lostContact = event.getPayloadData() != null && event.getPayloadData().contains("LOST_CONTACT");
        if (lostContact) {
            risk = Math.max(risk, intValue(definition.get("lostContactRisk"), 650));
        }
        risk = Math.max(0, Math.min(1000, risk));
        int critical = intValue(definition.get("criticalThreshold"), 600);
        int high = intValue(definition.get("highThreshold"), 300);
        int medium = intValue(definition.get("mediumThreshold"), 100);
        String level = risk >= critical ? "CRITICAL" : risk >= high ? "HIGH" : risk >= medium ? "MEDIUM" : "LOW";
        String reason = lostContact ? "催收失联命中" + version.getVersionNo()
            : (StringUtils.isBlank(text(definition.get("reason"))) ? event.getEventType() + "命中" : text(definition.get("reason")))
                + version.getVersionNo();
        List<String> actions = configuredActions(definition.get("actions"), event, level);
        return new Evaluation(new PostloanStrategy.Assessment(level, behaviorScore,
            BigDecimal.valueOf(risk).setScale(2, RoundingMode.HALF_UP), reason), actions);
    }

    private List<String> configuredActions(Object configured, RiskEvent event, String level) {
        List<String> actions = new ArrayList<>();
        if (configured instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> map) {
                    String type = text(map.get("type") == null ? map.get("actionType") : map.get("type"));
                    if (StringUtils.isBlank(type)) {
                        continue;
                    }
                    String minLevel = text(map.get("minLevel"));
                    String maxLevel = text(map.get("maxLevel"));
                    String eventType = text(map.get("eventType"));
                    if (StringUtils.isNotBlank(minLevel) && rank(level) < rank(minLevel.toUpperCase(Locale.ROOT))) {
                        continue;
                    }
                    if (StringUtils.isNotBlank(maxLevel) && rank(level) > rank(maxLevel.toUpperCase(Locale.ROOT))) {
                        continue;
                    }
                    if (StringUtils.isNotBlank(eventType) && !eventType.equalsIgnoreCase(event.getEventType())) {
                        continue;
                    }
                    actions.add(type.toUpperCase(Locale.ROOT));
                } else if (item != null && StringUtils.isNotBlank(item.toString())) {
                    actions.add(item.toString().trim().toUpperCase(Locale.ROOT));
                }
            }
            return actions.stream().distinct().toList();
        }
        if ("OVERDUE".equals(event.getEventType())) {
            actions.add("COLLECTION");
            if (rank(level) >= rank("HIGH")) {
                actions.add("FREEZE");
            }
        } else if (event.getPayloadData() != null && event.getPayloadData().contains("LOST_CONTACT")) {
            actions.add("COLLECTION");
        } else if ("PROMISE_BROKEN".equals(event.getEventType())) {
            actions.add("COLLECTION");
        }
        return actions;
    }

    private void recordDiff(RiskEvent event, RiskPostloanStrategyVersion champion,
                            RiskPostloanStrategyVersion candidate, String mode, String applied,
                            Evaluation championEval, Evaluation candidateEval) {
        if (diffMapper == null) {
            return;
        }
        Map<String, Object> diff = new LinkedHashMap<>();
        boolean changed = !Objects.equals(championEval.assessment().level(), candidateEval.assessment().level())
            || championEval.assessment().riskScore().compareTo(candidateEval.assessment().riskScore()) != 0
            || !Objects.equals(championEval.actionTypes(), candidateEval.actionTypes());
        diff.put("changed", changed);
        diff.put("championLevel", championEval.assessment().level());
        diff.put("candidateLevel", candidateEval.assessment().level());
        diff.put("championActions", championEval.actionTypes());
        diff.put("candidateActions", candidateEval.actionTypes());
        RiskPostloanStrategyDiff row = new RiskPostloanStrategyDiff();
        row.setDiffId(IdWorker.getId());
        row.setEventId(StringUtils.blankToDefault(event.getEventId(), ""));
        row.setCustomerId(event.getCustomerId());
        row.setLoanContractId(event.getLoanContractId());
        row.setChampionVersionId(champion.getVersionId());
        row.setCandidateVersionId(candidate.getVersionId());
        row.setCandidateMode(mode);
        row.setAppliedFlag(applied);
        row.setChampionResultJson(jsonMapper.writeValueAsString(championEval.assessment()));
        row.setCandidateResultJson(jsonMapper.writeValueAsString(candidateEval.assessment()));
        row.setDiffJson(jsonMapper.writeValueAsString(diff));
        LocalDateTime occurred = event.getOccurredTime() == null ? LocalDateTime.now() : event.getOccurredTime();
        row.setOccurredTime(occurred);
        row.setCreateTime(LocalDateTime.now());
        row.setDelFlag("0");
        diffMapper.insert(row);
    }

    private boolean grayHit(RiskPostloanStrategyVersion version, RiskEvent event) {
        BigDecimal percentage = version.getGrayPercentage() == null ? BigDecimal.ZERO : version.getGrayPercentage();
        if (percentage.compareTo(BigDecimal.valueOf(100)) >= 0) {
            return true;
        }
        if (percentage.signum() <= 0) {
            return false;
        }
        String hash = EncryptUtils.encryptBySha256(StringUtils.blankToDefault(event.getEventId(), "")
            + "|" + StringUtils.blankToDefault(String.valueOf(event.getCustomerId()), "")
            + "|" + version.getVersionId());
        int bucket = (int) Math.floorMod(Long.parseLong(hash.substring(0, 8), 16), 10000L);
        return BigDecimal.valueOf(bucket).compareTo(percentage.multiply(BigDecimal.valueOf(100))) < 0;
    }

    private boolean matches(RiskPostloanStrategyVersion version, RouteContext context) {
        return matchesText(version.getProductCode(), context.productCode())
            && stageMatches(version.getOverdueStage(), context.overdueStage())
            && matchesText(version.getCustomerGroup(), context.customerGroup())
            && (version.getMinBehaviorScore() == null
                || context.behaviorScore().compareTo(version.getMinBehaviorScore()) >= 0)
            && (version.getMaxBehaviorScore() == null
                || context.behaviorScore().compareTo(version.getMaxBehaviorScore()) <= 0);
    }

    private boolean matchesText(String configured, String actual) {
        String rule = StringUtils.blankToDefault(configured, "*").trim();
        return "*".equals(rule) || rule.isEmpty() || rule.equalsIgnoreCase(StringUtils.blankToDefault(actual, ""));
    }

    private boolean stageMatches(String configured, String actual) {
        String rule = StringUtils.blankToDefault(configured, "ALL").trim().toUpperCase(Locale.ROOT);
        if ("ALL".equals(rule) || "*".equals(rule)) {
            return true;
        }
        if (rule.endsWith("+")) {
            return stageRank(actual) >= stageRank(rule.substring(0, rule.length() - 1));
        }
        return rule.equals(actual);
    }

    private int stageRank(String stage) {
        if (stage == null) {
            return 0;
        }
        String normalized = stage.toUpperCase(Locale.ROOT);
        if (normalized.startsWith("M") && normalized.length() > 1 && Character.isDigit(normalized.charAt(1))) {
            return normalized.charAt(1) - '0';
        }
        return switch (normalized) {
            case "M1" -> 1;
            case "M2" -> 2;
            case "M3" -> 3;
            case "M4" -> 4;
            default -> 0;
        };
    }

    private RouteContext routeContext(RiskEvent event, RiskBehaviorView view) {
        RemoteRiskEventBo payload = parsePayload(event);
        Map<String, Object> snapshot = payload == null || payload.getContextSnapshot() == null
            ? Map.of() : payload.getContextSnapshot();
        Map<String, Object> extensions = payload == null || payload.getExtensions() == null
            ? Map.of() : payload.getExtensions();
        String product = firstText(snapshot.get("productCode"), snapshot.get("productId"),
            extensions.get("productCode"), event.getProductId() == null ? null : event.getProductId());
        String group = firstText(snapshot.get("customerGroup"), extensions.get("customerGroup"),
            view == null || view.getRecalcReason() == null ? null : null);
        Object overdueDays = snapshot.get("overdueDays") != null ? snapshot.get("overdueDays")
            : event.getOverdueDays() != null ? event.getOverdueDays() : snapshot.get("overdue_days");
        int days = intValue(overdueDays, 0);
        String stage = days <= 0 ? "M0" : days <= 30 ? "M1" : days <= 60 ? "M2" : days <= 90 ? "M3" : "M4";
        BigDecimal score = view == null || view.getBehaviorScore() == null
            ? BigDecimal.valueOf(1000) : view.getBehaviorScore();
        return new RouteContext(product, stage, group, score);
    }

    private RemoteRiskEventBo parsePayload(RiskEvent event) {
        if (event == null || StringUtils.isBlank(event.getPayloadData())) {
            return null;
        }
        try {
            return jsonMapper.readValue(event.getPayloadData(), RemoteRiskEventBo.class);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseDefinition(String definitionJson) {
        if (StringUtils.isBlank(definitionJson)) {
            return Map.of();
        }
        try {
            return jsonMapper.readValue(definitionJson, Map.class);
        } catch (RuntimeException exception) {
            throw new ServiceException("贷后策略定义JSON不合法", exception);
        }
    }

    private String artifactHash(RiskPostloanStrategyVersion version) {
        Map<String, Object> canonical = new LinkedHashMap<>();
        canonical.put("strategyId", version.getStrategyId());
        canonical.put("versionNo", version.getVersionNo());
        canonical.put("releaseMode", version.getReleaseMode());
        canonical.put("grayPercentage", version.getGrayPercentage());
        canonical.put("productCode", version.getProductCode());
        canonical.put("overdueStage", version.getOverdueStage());
        canonical.put("customerGroup", version.getCustomerGroup());
        canonical.put("minBehaviorScore", version.getMinBehaviorScore());
        canonical.put("maxBehaviorScore", version.getMaxBehaviorScore());
        canonical.put("definitionJson", version.getDefinitionJson());
        return EncryptUtils.encryptBySha256(jsonMapper.writeValueAsString(canonical));
    }

    private String normalizeMode(String mode) {
        String normalized = StringUtils.isBlank(mode) ? "CHAMPION" : mode.trim().toUpperCase(Locale.ROOT);
        if ("ONLINE".equals(normalized)) {
            normalized = "CHAMPION";
        }
        if (!RELEASE_MODES.contains(normalized)) {
            throw new ServiceException("贷后策略发布模式仅支持CHAMPION、SHADOW或GRAY");
        }
        return normalized;
    }

    private BigDecimal normalizeGray(String mode, BigDecimal grayPercentage) {
        if ("CHAMPION".equals(mode)) {
            return BigDecimal.valueOf(100);
        }
        BigDecimal gray = grayPercentage == null ? BigDecimal.ZERO : grayPercentage;
        if (gray.signum() <= 0 || gray.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new ServiceException("影子或灰度流量比例必须大于0且不超过100");
        }
        return gray;
    }

    private void validateStage(String stage) {
        if (!Set.of("ALL", "M0", "M1", "M2", "M3", "M4", "M1+", "M2+", "M3+").contains(stage)) {
            throw new ServiceException("不支持的逾期阶段路由条件: " + stage);
        }
    }

    private String defaultStar(String value) {
        return StringUtils.isBlank(value) ? "*" : value.trim();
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

    private RiskPostloanStrategyVersion requiredVersion(Long versionId) {
        RiskPostloanStrategyVersion version = versionId == null ? null : versionMapper.selectById(versionId);
        if (version == null) {
            throw new ServiceException("贷后策略版本不存在: " + versionId);
        }
        return version;
    }

    private PostloanStrategyVersionVo toVo(RiskPostloanStrategyVersion version, RiskPostloanStrategy strategy) {
        PostloanStrategyVersionVo vo = new PostloanStrategyVersionVo();
        vo.setVersionId(version.getVersionId());
        vo.setStrategyId(version.getStrategyId());
        vo.setStrategyCode(strategy == null ? "" : strategy.getStrategyCode());
        vo.setStrategyName(strategy == null ? "" : strategy.getStrategyName());
        vo.setVersionNo(version.getVersionNo());
        vo.setReleaseMode(version.getReleaseMode());
        vo.setGrayPercentage(version.getGrayPercentage());
        vo.setProductCode(version.getProductCode());
        vo.setOverdueStage(version.getOverdueStage());
        vo.setCustomerGroup(version.getCustomerGroup());
        vo.setMinBehaviorScore(version.getMinBehaviorScore());
        vo.setMaxBehaviorScore(version.getMaxBehaviorScore());
        vo.setDefinitionJson(version.getDefinitionJson());
        vo.setVersionStatus(version.getVersionStatus());
        vo.setArtifactHash(version.getArtifactHash());
        vo.setSubmittedBy(version.getSubmittedBy());
        vo.setApprovedBy(version.getApprovedBy());
        vo.setApprovedTime(version.getApprovedTime());
        vo.setApprovalOpinion(version.getApprovalOpinion());
        vo.setEffectiveTime(version.getEffectiveTime());
        vo.setExpireTime(version.getExpireTime());
        vo.setPreviousVersionId(version.getPreviousVersionId());
        vo.setPriority(version.getPriority());
        vo.setRemark(version.getRemark());
        return vo;
    }

    private String appendRemark(String current, String addition) {
        String base = StringUtils.blankToDefault(current, "");
        String joined = base.isEmpty() ? addition : base + ";" + addition;
        return joined.length() <= 500 ? joined : joined.substring(0, 500);
    }

    private int rank(String level) {
        return switch (StringUtils.blankToDefault(level, "").toUpperCase(Locale.ROOT)) {
            case "CRITICAL" -> 4;
            case "HIGH" -> 3;
            case "MEDIUM" -> 2;
            default -> 1;
        };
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

    private String text(Object value) {
        return value == null ? null : value.toString().trim();
    }

    private String firstText(Object... values) {
        for (Object value : values) {
            if (value != null && StringUtils.isNotBlank(value.toString())) {
                return value.toString().trim();
            }
        }
        return "";
    }

    private record RouteContext(String productCode, String overdueStage, String customerGroup,
                                BigDecimal behaviorScore) {
    }

    private record MatchedVersion(RiskPostloanStrategyVersion version, RiskPostloanStrategy strategy) {
    }

    private record Evaluation(PostloanStrategy.Assessment assessment, List<String> actionTypes) {
    }

    /** 贷后策略评估结果：包含冠军、实际生效版本（灰度命中时）及影子差异证据引用。 */
    public record PostloanStrategyDecision(
        Long strategyId,
        Long championVersionId,
        Long versionId,
        String versionNo,
        String appliedVersion,
        String releaseMode,
        PostloanStrategy.Assessment assessment,
        List<String> actionTypes,
        boolean legacy,
        Long shadowVersionId,
        Long grayVersionId,
        String championVersionNo,
        boolean grayApplied
    ) {
    }
}

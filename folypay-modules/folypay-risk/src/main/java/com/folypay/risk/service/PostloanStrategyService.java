package com.folypay.risk.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.api.domain.RemoteRiskEventBo;
import com.folypay.risk.config.properties.RiskPostloanProperties;
import com.folypay.risk.core.postloan.PostloanPolicyDefinitionCodec;
import com.folypay.risk.core.postloan.PostloanPolicyEvaluator;
import com.folypay.risk.domain.RiskBehaviorView;
import com.folypay.risk.domain.RiskEvent;
import com.folypay.risk.domain.RiskPostloanStrategy;
import com.folypay.risk.domain.RiskPostloanStrategyDiff;
import com.folypay.risk.domain.RiskPostloanStrategyLifecycle;
import com.folypay.risk.domain.RiskPostloanStrategyVersion;
import com.folypay.risk.domain.bo.PostloanStrategyVersionBo;
import com.folypay.risk.domain.bo.PostloanStrategyCreateBo;
import com.folypay.risk.domain.vo.PostloanStrategyVersionVo;
import com.folypay.risk.event.PostloanStrategy;
import com.folypay.risk.mapper.RiskPostloanStrategyDiffMapper;
import com.folypay.risk.mapper.RiskPostloanStrategyLifecycleMapper;
import com.folypay.risk.mapper.RiskPostloanStrategyMapper;
import com.folypay.risk.mapper.RiskPostloanStrategyVersionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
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
import java.util.UUID;

/**
 * 数据库版本化贷后策略：按产品、逾期阶段、客群与行为评分路由冠军版本，
 * 支持审批、发布、回滚，以及影子/灰度候选版本评估并保留差异证据。
 */
@RequiredArgsConstructor
@Service
public class PostloanStrategyService {

    private static final Set<String> RELEASE_MODES = Set.of("CHAMPION", "SHADOW", "GRAY");
    private static final String LEGACY_VERSION = "POSTLOAN_V1";
    private static final PostloanPolicyDefinitionCodec DEFINITION_CODEC = new PostloanPolicyDefinitionCodec();
    private static final PostloanPolicyEvaluator POLICY_EVALUATOR = new PostloanPolicyEvaluator();

    private final RiskPostloanStrategyMapper strategyMapper;
    private final RiskPostloanStrategyVersionMapper versionMapper;
    private final RiskPostloanStrategyDiffMapper diffMapper;
    private final JsonMapper jsonMapper;
    private final RiskPostloanProperties properties;

    @Autowired(required = false)
    private RiskPostloanStrategyLifecycleMapper lifecycleMapper;

    @Autowired(required = false)
    private PostloanStrategyLifecycleService lifecycleService;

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

    /** 后管创建结构化版本；提交人只取服务端会话身份。 */
    @Transactional(rollbackFor = Exception.class)
    public PostloanStrategyVersionVo createStructuredVersion(PostloanStrategyCreateBo bo, String actor) {
        if (bo == null || StringUtils.isBlank(actor)) {
            throw new ServiceException("结构化贷后策略和提交人不能为空");
        }
        validateScoreRange(bo.getMinBehaviorScore(), bo.getMaxBehaviorScore());
        if (bo.getPriority() == null || bo.getPriority() <= 0) {
            throw new ServiceException("贷后策略优先级必须为正整数");
        }
        PostloanStrategyVersionBo legacy = new PostloanStrategyVersionBo();
        legacy.setStrategyCode(bo.getStrategyCode());
        legacy.setStrategyName(bo.getStrategyName());
        legacy.setVersionNo(bo.getVersionNo());
        legacy.setReleaseMode(bo.getReleaseMode());
        legacy.setGrayPercentage(bo.getGrayPercentage());
        legacy.setProductCode(bo.getProductCode());
        legacy.setOverdueStage(bo.getOverdueStage());
        legacy.setCustomerGroup(bo.getCustomerGroup());
        legacy.setMinBehaviorScore(bo.getMinBehaviorScore());
        legacy.setMaxBehaviorScore(bo.getMaxBehaviorScore());
        legacy.setDefinitionJson(DEFINITION_CODEC.encode(bo.getDefinition()));
        legacy.setSubmittedBy(actor.trim());
        legacy.setEffectiveTime(bo.getEffectiveTime());
        legacy.setExpireTime(bo.getExpireTime());
        legacy.setPriority(bo.getPriority());
        legacy.setRemark(bo.getRemark());
        return createVersion(legacy);
    }

    private void validateScoreRange(BigDecimal min, BigDecimal max) {
        BigDecimal zero = BigDecimal.ZERO;
        BigDecimal full = BigDecimal.valueOf(1000);
        if ((min != null && (min.compareTo(zero) < 0 || min.compareTo(full) > 0))
            || (max != null && (max.compareTo(zero) < 0 || max.compareTo(full) > 0))
            || (min != null && max != null && min.compareTo(max) > 0)) {
            throw new ServiceException("行为评分范围必须在0到1000之间且下限不高于上限");
        }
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
        recordLifecycle(version, "APPROVE", normalized, opinion, "PENDING_APPROVAL", "APPROVED",
            null, Map.of("approvedBy", normalized));
        return toVo(version, strategyMapper.selectById(version.getStrategyId()));
    }

    /** 驳回待审批版本。 */
    @Transactional(rollbackFor = Exception.class)
    public PostloanStrategyVersionVo reject(Long versionId, String approver, String opinion) {
        if (StringUtils.isBlank(approver)) {
            throw new ServiceException("贷后策略驳回人不能为空");
        }
        RiskPostloanStrategyVersion version = requiredVersion(versionId);
        if (!"PENDING_APPROVAL".equals(version.getVersionStatus())) {
            throw new ServiceException("仅待审批的贷后策略版本可以驳回");
        }
        if (StringUtils.isNotBlank(version.getSubmittedBy())
            && version.getSubmittedBy().trim().equals(approver.trim())) {
            throw new ServiceException("贷后策略提交人不能驳回自己提交的版本");
        }
        version.setVersionStatus("REJECTED");
        version.setApprovedBy(StringUtils.blankToDefault(approver, ""));
        version.setApprovedTime(LocalDateTime.now());
        version.setApprovalOpinion(StringUtils.blankToDefault(opinion, ""));
        versionMapper.updateById(version);
        recordLifecycle(version, "REJECT", approver, opinion, "PENDING_APPROVAL", "REJECTED", null, Map.of());
        return toVo(version, strategyMapper.selectById(version.getStrategyId()));
    }

    /** 兼容入口；后管必须使用带操作人、原因和预期冠军版本的受控激活。 */
    public PostloanStrategyVersionVo activate(Long versionId, LocalDateTime activationTime) {
        return activateControlled(versionId, activationTime, "system", "compatibility", null, false);
    }

    /** 受控激活：校验范围门禁、并发冠军和结构化定义，并追加生命周期证据。 */
    @Transactional(rollbackFor = Exception.class)
    public PostloanStrategyVersionVo activateControlled(Long versionId, LocalDateTime activationTime, String actor,
                                                        String reason, Long expectedChampionVersionId,
                                                        boolean controlled) {
        RiskPostloanStrategyVersion version = requiredVersion(versionId);
        if (!"APPROVED".equals(version.getVersionStatus())) {
            throw new ServiceException("仅已批准的贷后策略版本可以激活");
        }
        String operator = StringUtils.blankToDefault(actor, "").trim();
        if (controlled && (operator.isEmpty() || StringUtils.isBlank(reason))) {
            throw new ServiceException("受控激活必须记录操作人和原因");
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
        if (controlled && !DEFINITION_CODEC.isStructured(version.getDefinitionJson())) {
            throw new ServiceException("历史非结构化贷后策略不能直接激活，请结构化创建新版本");
        }
        String before = version.getVersionStatus();
        List<RiskPostloanStrategyVersion> published = publishedVersions(strategy.getStrategyId());
        if ("CHAMPION".equals(version.getReleaseMode())) {
            if (controlled && !Objects.equals(expectedChampionVersionId, strategy.getCurrentVersionId())) {
                recordLifecycle(version, "ACTIVATE_CONFLICT", operator, reason, before, before, strategy.getCurrentVersionId(),
                    Map.of("expectedChampionVersionId", String.valueOf(expectedChampionVersionId),
                        "actualChampionVersionId", String.valueOf(strategy.getCurrentVersionId())));
                throw new ServiceException("当前冠军已变化，请刷新后重新确认发布");
            }
            for (RiskPostloanStrategyVersion current : published) {
                if (!Objects.equals(current.getVersionId(), version.getVersionId())
                    && "CHAMPION".equals(current.getReleaseMode()) && effectiveAt(current, now)) {
                    if (!Objects.equals(current.getVersionId(), strategy.getCurrentVersionId())
                        && Objects.equals(current.getPriority(), version.getPriority())
                        && scopesOverlap(current, version)) {
                        throw new ServiceException("同优先级冠军路由重叠: " + current.getVersionNo());
                    }
                    current.setVersionStatus("ARCHIVED");
                    current.setRemark(appendRemark(current.getRemark(), "supersededBy=" + version.getVersionNo()));
                    versionMapper.updateById(current);
                    recordLifecycle(current, "ARCHIVE", operator, reason, "PUBLISHED", "ARCHIVED",
                        version.getVersionId(), Map.of("supersededBy", version.getVersionNo()));
                    version.setPreviousVersionId(current.getVersionId());
                }
            }
            if (controlled) {
                if (strategyMapper.compareAndSwitchChampion(strategy.getStrategyId(), expectedChampionVersionId,
                    version.getVersionId()) <= 0) {
                    recordLifecycle(version, "ACTIVATE_CONFLICT", operator, reason, before, before,
                        strategy.getCurrentVersionId(), Map.of("concurrentChampionChange", true));
                    throw new ServiceException("当前冠军已变化，请刷新后重新确认发布");
                }
            } else {
                strategy.setCurrentVersionId(version.getVersionId());
                strategyMapper.updateById(strategy);
            }
        } else if (controlled) {
            List<RiskPostloanStrategyVersion> allPublished = versionMapper.selectPublished();
            if (allPublished == null || allPublished.stream().noneMatch(champion ->
                "CHAMPION".equals(champion.getReleaseMode()) && effectiveAt(champion, now)
                    && routeCovers(champion, version))) {
                throw new ServiceException("缺少覆盖目标产品、逾期阶段和客群的已生效冠军，不能激活影子或灰度版本");
            }
        }
        version.setVersionStatus("PUBLISHED");
        version.setEffectiveTime(version.getEffectiveTime() == null ? now : version.getEffectiveTime());
        if (StringUtils.isNotBlank(reason)) {
            version.setRemark(appendRemark(version.getRemark(), "activatedBy=" + operator + ";reason=" + reason));
        }
        if (versionMapper.updateById(version) <= 0) {
            throw new ServiceException("贷后策略版本激活失败");
        }
        recordLifecycle(version, "ACTIVATE", operator, reason, before, "PUBLISHED", null,
            Map.of("releaseMode", version.getReleaseMode(), "expectedChampionVersionId",
                String.valueOf(expectedChampionVersionId)));
        return toVo(version, strategy);
    }

    /** 暂停已发布候选版本，后续事件不再使用。 */
    @Transactional(rollbackFor = Exception.class)
    public PostloanStrategyVersionVo pause(Long versionId, String actor, String reason) {
        return transitionPublished(versionId, actor, reason, "PAUSED", "PAUSE");
    }

    /** 停止已发布或已暂停版本，停止后不能恢复。 */
    @Transactional(rollbackFor = Exception.class)
    public PostloanStrategyVersionVo stop(Long versionId, String actor, String reason) {
        if (StringUtils.isBlank(reason)) {
            throw new ServiceException("停止贷后策略必须填写原因");
        }
        RiskPostloanStrategyVersion version = requiredVersion(versionId);
        if (!Set.of("PUBLISHED", "PAUSED").contains(version.getVersionStatus())) {
            throw new ServiceException("仅已发布或已暂停的贷后策略版本可以停止");
        }
        return transitionPublished(versionId, actor, reason, "STOPPED", "STOP");
    }

    private PostloanStrategyVersionVo transitionPublished(Long versionId, String actor, String reason,
                                                           String targetStatus, String action) {
        if (StringUtils.isBlank(actor) || StringUtils.isBlank(reason)) {
            throw new ServiceException("贷后策略状态变更必须记录操作人和原因");
        }
        RiskPostloanStrategyVersion version = requiredVersion(versionId);
        if (!Set.of("PUBLISHED", "PAUSED").contains(version.getVersionStatus())
            || ("PAUSED".equals(targetStatus) && !"PUBLISHED".equals(version.getVersionStatus()))) {
            throw new ServiceException("贷后策略版本当前状态不允许" + action);
        }
        String before = version.getVersionStatus();
        version.setVersionStatus(targetStatus);
        version.setRemark(appendRemark(version.getRemark(), action.toLowerCase(Locale.ROOT) + "By=" + actor
            + ";reason=" + reason));
        if (versionMapper.updateById(version) <= 0) {
            throw new ServiceException("贷后策略状态保存失败");
        }
        recordLifecycle(version, action, actor, reason, before, targetStatus, null, Map.of());
        return toVo(version, strategyMapper.selectById(version.getStrategyId()));
    }

    /** 回滚申请：复制历史版本为新待审批冠军版本，不修改目标历史版本。 */
    @Transactional(rollbackFor = Exception.class)
    public PostloanStrategyVersionVo rollback(Long targetVersionId, String operator, String reason) {
        if (StringUtils.isBlank(operator) || StringUtils.isBlank(reason)) {
            throw new ServiceException("回滚申请必须记录操作人和原因");
        }
        RiskPostloanStrategyVersion target = requiredVersion(targetVersionId);
        if (!Set.of("PUBLISHED", "ARCHIVED", "ROLLED_BACK", "PAUSED", "STOPPED").contains(target.getVersionStatus())) {
            throw new ServiceException("仅历史有效版本可以申请回滚");
        }
        RiskPostloanStrategyVersion candidate = copyForRelease(target, operator, reason);
        if (versionMapper.insert(candidate) <= 0) {
            throw new ServiceException("贷后策略回滚版本保存失败");
        }
        recordLifecycle(target, "ROLLBACK_REQUEST", operator, reason, target.getVersionStatus(),
            target.getVersionStatus(), candidate.getVersionId(), Map.of("rollbackVersionNo", candidate.getVersionNo()));
        return toVo(candidate, strategyMapper.selectById(candidate.getStrategyId()));
    }

    /** 兼容旧调用：生成待审批回滚版本。 */
    public PostloanStrategyVersionVo rollback(Long targetVersionId, String operator) {
        return rollback(targetVersionId, operator, "compatibility rollback request");
    }

    private RiskPostloanStrategyVersion copyForRelease(RiskPostloanStrategyVersion target, String operator, String reason) {
        RiskPostloanStrategyVersion copy = new RiskPostloanStrategyVersion();
        copy.setVersionId(IdWorker.getId());
        copy.setStrategyId(target.getStrategyId());
        copy.setVersionNo("RB-" + copy.getVersionId());
        copy.setReleaseMode("CHAMPION");
        copy.setProductCode(target.getProductCode());
        copy.setOverdueStage(target.getOverdueStage());
        copy.setCustomerGroup(target.getCustomerGroup());
        copy.setMinBehaviorScore(target.getMinBehaviorScore());
        copy.setMaxBehaviorScore(target.getMaxBehaviorScore());
        copy.setDefinitionJson(target.getDefinitionJson());
        copy.setVersionStatus("PENDING_APPROVAL");
        copy.setSubmittedBy(operator);
        copy.setApprovedBy("");
        copy.setApprovalOpinion("");
        copy.setPreviousVersionId(target.getVersionId());
        copy.setPriority(target.getPriority());
        copy.setEffectiveTime(LocalDateTime.now());
        copy.setRemark("回滚自" + target.getVersionNo() + ";reason=" + reason);
        copy.setDelFlag("0");
        copy.setArtifactHash(artifactHash(copy));
        return copy;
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
                List.of(), true, null, null, null, false, false, null, null);
        }
        List<RiskPostloanStrategyVersion> published = versionMapper.selectPublished();
        if (published == null || published.isEmpty()) {
            throw new ServiceException("未找到已发布的贷后策略版本");
        }
        LocalDateTime evaluationTime = event.getOccurredTime() == null
            ? (event.getReceivedTime() == null ? LocalDateTime.now() : event.getReceivedTime())
            : event.getOccurredTime();
        RouteContext context = routeContext(event, view);
        List<MatchedVersion> matching = new ArrayList<>();
        Map<Long, RiskPostloanStrategy> strategies = new LinkedHashMap<>();
        for (RiskPostloanStrategyVersion version : published) {
            if (!effectiveAt(version, evaluationTime)) {
                continue;
            }
            if (!matches(version, context)) {
                continue;
            }
            if (!scorePathAvailable(version, context)) {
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
            gray == null ? null : gray.version().getVersionId(), champion.version().getVersionNo(), grayApplied,
            effective.missingBehaviorScore(), effective.missingPath(), effective.degradationReason());
    }

    private MatchedVersion firstMatching(List<MatchedVersion> matching, String mode) {
        return matching.stream().filter(item -> mode.equals(item.version().getReleaseMode()))
            .findFirst().orElse(null);
    }

    private boolean effectiveAt(RiskPostloanStrategyVersion version, LocalDateTime evaluationTime) {
        if (!"PUBLISHED".equals(version.getVersionStatus())) {
            return false;
        }
        if (version.getEffectiveTime() != null && evaluationTime.isBefore(version.getEffectiveTime())) {
            return false;
        }
        return version.getExpireTime() == null || evaluationTime.isBefore(version.getExpireTime());
    }

    private List<RiskPostloanStrategyVersion> publishedVersions(Long strategyId) {
        List<RiskPostloanStrategyVersion> values = versionMapper.selectList(QueryBuilder
            .lambda(RiskPostloanStrategyVersion.class)
            .eq(RiskPostloanStrategyVersion::getStrategyId, strategyId)
            .eq(RiskPostloanStrategyVersion::getVersionStatus, "PUBLISHED")
            .build());
        return values == null ? List.of() : values;
    }

    private boolean routeCovers(RiskPostloanStrategyVersion champion, RiskPostloanStrategyVersion target) {
        if (!textCovers(champion.getProductCode(), target.getProductCode())
            || !textCovers(champion.getCustomerGroup(), target.getCustomerGroup())) {
            return false;
        }
        for (String stage : List.of("M0", "M1", "M2", "M3", "M4")) {
            if (stageMatches(target.getOverdueStage(), stage) && !stageMatches(champion.getOverdueStage(), stage)) {
                return false;
            }
        }
        if (champion.getMinBehaviorScore() == null && champion.getMaxBehaviorScore() == null) {
            return true;
        }
        if (target.getMinBehaviorScore() == null || target.getMaxBehaviorScore() == null) {
            return false;
        }
        return (champion.getMinBehaviorScore() == null
            || target.getMinBehaviorScore().compareTo(champion.getMinBehaviorScore()) >= 0)
            && (champion.getMaxBehaviorScore() == null
            || target.getMaxBehaviorScore().compareTo(champion.getMaxBehaviorScore()) <= 0);
    }

    private boolean scopesOverlap(RiskPostloanStrategyVersion left, RiskPostloanStrategyVersion right) {
        if (!wildcardOrEqual(left.getProductCode(), right.getProductCode())
            || !wildcardOrEqual(left.getCustomerGroup(), right.getCustomerGroup())) {
            return false;
        }
        boolean stageOverlap = false;
        for (String stage : List.of("M0", "M1", "M2", "M3", "M4")) {
            stageOverlap |= stageMatches(left.getOverdueStage(), stage) && stageMatches(right.getOverdueStage(), stage);
        }
        if (!stageOverlap) {
            return false;
        }
        BigDecimal leftMin = left.getMinBehaviorScore() == null ? BigDecimal.ZERO : left.getMinBehaviorScore();
        BigDecimal leftMax = left.getMaxBehaviorScore() == null ? BigDecimal.valueOf(1000) : left.getMaxBehaviorScore();
        BigDecimal rightMin = right.getMinBehaviorScore() == null ? BigDecimal.ZERO : right.getMinBehaviorScore();
        BigDecimal rightMax = right.getMaxBehaviorScore() == null ? BigDecimal.valueOf(1000) : right.getMaxBehaviorScore();
        return leftMin.compareTo(rightMax) <= 0 && rightMin.compareTo(leftMax) <= 0;
    }

    private boolean textCovers(String champion, String target) {
        String rule = StringUtils.blankToDefault(champion, "*").trim();
        return "*".equals(rule) || rule.isEmpty() || rule.equalsIgnoreCase(StringUtils.blankToDefault(target, ""));
    }

    private boolean wildcardOrEqual(String left, String right) {
        String a = StringUtils.blankToDefault(left, "*").trim();
        String b = StringUtils.blankToDefault(right, "*").trim();
        return "*".equals(a) || "*".equals(b) || a.isEmpty() || b.isEmpty() || a.equalsIgnoreCase(b);
    }

    private Evaluation evaluate(RiskPostloanStrategyVersion version, RiskPostloanStrategy strategy,
                                RiskEvent event, RiskBehaviorView view, RouteContext context) {
        Map<String, Object> definition = parseDefinition(version.getDefinitionJson());
        boolean lostContact = event.getPayloadData() != null && event.getPayloadData().contains("LOST_CONTACT");
        PostloanPolicyEvaluator.Result result = POLICY_EVALUATOR.evaluate(definition, event.getEventType(),
            lostContact, context.behaviorScore());
        PostloanStrategy.Assessment assessment = result.assessment();
        String reason = StringUtils.blankToDefault(assessment.reason(), "贷后事件命中") + version.getVersionNo();
        return new Evaluation(new PostloanStrategy.Assessment(assessment.level(), assessment.behaviorScore(),
            assessment.riskScore(), reason), result.actions(), result.missingBehaviorScore(),
            result.missingPath(), result.degradationReason());
    }

    private boolean scorePathAvailable(RiskPostloanStrategyVersion version, RouteContext context) {
        if (context.behaviorScore() != null) {
            return true;
        }
        Map<String, Object> definition = parseDefinition(version.getDefinitionJson());
        String path = text(definition.get("missingBehaviorScorePath"));
        return !"SKIP".equalsIgnoreCase(StringUtils.blankToDefault(path, ""));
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
            || decimalDifferent(championEval.assessment().riskScore(), candidateEval.assessment().riskScore())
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

    private boolean decimalDifferent(BigDecimal left, BigDecimal right) {
        if (left == null || right == null) {
            return left != right;
        }
        return left.compareTo(right) != 0;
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
        boolean scoreConstraints = version.getMinBehaviorScore() != null || version.getMaxBehaviorScore() != null;
        if (scoreConstraints && context.behaviorScore() == null) {
            return false;
        }
        return matchesText(version.getProductCode(), context.productCode())
            && stageMatches(version.getOverdueStage(), context.overdueStage())
            && matchesText(version.getCustomerGroup(), context.customerGroup())
            && (!scoreConstraints || version.getMinBehaviorScore() == null
                || context.behaviorScore().compareTo(version.getMinBehaviorScore()) >= 0)
            && (!scoreConstraints || version.getMaxBehaviorScore() == null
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
        BigDecimal score = view == null ? null : view.getBehaviorScore();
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

    PostloanStrategyVersionVo toVo(RiskPostloanStrategyVersion version, RiskPostloanStrategy strategy) {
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

    /** 追加生命周期事实；旧单元测试未注入时不影响核心状态转换。 */
    private void recordLifecycle(RiskPostloanStrategyVersion version, String action, String actor, String reason,
                                 String before, String after, Long relatedVersionId, Map<String, Object> detail) {
        if ((lifecycleMapper == null && lifecycleService == null) || version == null) {
            return;
        }
        RiskPostloanStrategyLifecycle row = new RiskPostloanStrategyLifecycle();
        row.setLifecycleId(IdWorker.getId());
        row.setStrategyId(version.getStrategyId());
        row.setVersionId(version.getVersionId());
        row.setRelatedVersionId(relatedVersionId);
        row.setAction(action);
        row.setActor(StringUtils.blankToDefault(actor, ""));
        row.setReason(StringUtils.blankToDefault(reason, ""));
        row.setBeforeStatus(StringUtils.blankToDefault(before, ""));
        row.setAfterStatus(StringUtils.blankToDefault(after, ""));
        row.setRequestId(UUID.randomUUID().toString());
        row.setDetailJson(detail == null ? "{}" : jsonMapper.writeValueAsString(detail));
        row.setOccurredTime(LocalDateTime.now());
        if (lifecycleService != null) {
            lifecycleService.append(row);
        } else {
            lifecycleMapper.insert(row);
        }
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

    private record Evaluation(PostloanStrategy.Assessment assessment, List<String> actionTypes,
                              boolean missingBehaviorScore, String missingPath, String degradationReason) {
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
        boolean grayApplied,
        boolean missingBehaviorScore,
        String missingBehaviorScorePath,
        String degradationReason
    ) {
    }
}

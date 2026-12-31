package com.folypay.risk.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.core.postloan.PostloanPolicyDefinition;
import com.folypay.risk.core.postloan.PostloanPolicyDefinitionCodec;
import com.folypay.risk.core.postloan.PostloanPolicyEvaluator;
import com.folypay.risk.domain.RiskPostloanStrategy;
import com.folypay.risk.domain.RiskPostloanStrategyLifecycle;
import com.folypay.risk.domain.RiskPostloanStrategyVersion;
import com.folypay.risk.domain.bo.PostloanStrategyActionBo;
import com.folypay.risk.domain.bo.PostloanStrategyCreateBo;
import com.folypay.risk.domain.bo.PostloanStrategyPreviewBo;
import com.folypay.risk.domain.vo.PostloanStrategyVersionVo;
import com.folypay.risk.event.PostloanStrategy;
import com.folypay.risk.mapper.RiskPostloanStrategyLifecycleMapper;
import com.folypay.risk.mapper.RiskPostloanStrategyMapper;
import com.folypay.risk.mapper.RiskPostloanStrategyVersionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/** 贷后策略后管查询、试算与受控命令编排。 */
@Service
@RequiredArgsConstructor
public class PostloanStrategyAdminService {

    private final PostloanStrategyService strategyService;
    private final RiskPostloanStrategyMapper strategyMapper;
    private final RiskPostloanStrategyVersionMapper versionMapper;
    private final RiskPostloanStrategyLifecycleMapper lifecycleMapper;
    private final PostloanPolicyDefinitionCodec codec = new PostloanPolicyDefinitionCodec();
    private final PostloanPolicyEvaluator evaluator = new PostloanPolicyEvaluator();

    /** 分页查询版本并补充冠军、依赖冠军和可读定义。 */
    public PageResult<PostloanStrategyVersionVo> queryPage(String strategyCode, String status, String mode,
                                                            String productCode, String overdueStage,
                                                            PageQuery pageQuery) {
        if (StringUtils.isNotBlank(strategyCode) && strategyMapper.selectByCode(strategyCode.trim()) == null) {
            return PageResult.build(List.of(), 0);
        }
        List<RiskPostloanStrategyVersion> all = versionMapper.selectList(QueryBuilder
            .lambda(RiskPostloanStrategyVersion.class).orderByDesc(RiskPostloanStrategyVersion::getVersionId).build());
        if (all == null) {
            return PageResult.build(List.of(), 0);
        }
        Map<Long, RiskPostloanStrategy> strategies = new LinkedHashMap<>();
        List<RiskPostloanStrategyVersion> filtered = all.stream().filter(version -> {
            RiskPostloanStrategy strategy = strategies.computeIfAbsent(version.getStrategyId(), strategyMapper::selectById);
            return strategy != null
                && (StringUtils.isBlank(strategyCode) || strategyCode.trim().equalsIgnoreCase(strategy.getStrategyCode()))
                && (StringUtils.isBlank(status) || status.trim().equalsIgnoreCase(version.getVersionStatus()))
                && (StringUtils.isBlank(mode) || mode.trim().equalsIgnoreCase(version.getReleaseMode()))
                && (StringUtils.isBlank(productCode) || wildcardOrEqual(version.getProductCode(), productCode))
                && (StringUtils.isBlank(overdueStage) || stageCovers(version.getOverdueStage(), overdueStage));
        }).toList();
        int pageNum = pageQuery == null || pageQuery.getPageNum() == null ? 1 : Math.max(1, pageQuery.getPageNum());
        int pageSize = pageQuery == null || pageQuery.getPageSize() == null ? 20 : Math.min(200, Math.max(1, pageQuery.getPageSize()));
        int from = Math.min(filtered.size(), (pageNum - 1) * pageSize);
        int to = Math.min(filtered.size(), from + pageSize);
        List<PostloanStrategyVersionVo> rows = filtered.subList(from, to).stream()
            .map(version -> enrich(version, strategies.get(version.getStrategyId()), false)).toList();
        return PageResult.build(rows, filtered.size());
    }

    /** 查询版本详情、时间线和相对当前冠军的差异说明。 */
    public PostloanStrategyVersionVo detail(Long versionId) {
        RiskPostloanStrategyVersion version = requiredVersion(versionId);
        return enrich(version, strategyMapper.selectById(version.getStrategyId()), true);
    }

    /** 创建结构化待审批版本，调用者身份由 Controller 注入。 */
    public PostloanStrategyVersionVo create(PostloanStrategyCreateBo bo, String actor) {
        return detail(strategyService.createStructuredVersion(bo, actor).getVersionId());
    }

    public PostloanStrategyVersionVo approve(Long versionId, String actor, String opinion) {
        return detail(strategyService.approve(versionId, actor, opinion).getVersionId());
    }

    public PostloanStrategyVersionVo reject(Long versionId, String actor, String reason) {
        return detail(strategyService.reject(versionId, actor, reason).getVersionId());
    }

    public PostloanStrategyVersionVo activate(Long versionId, PostloanStrategyActionBo bo, String actor) {
        requireReason(bo);
        return detail(strategyService.activateControlled(versionId, LocalDateTime.now(), actor, bo.getReason(),
            bo.getExpectedChampionVersionId(), true).getVersionId());
    }

    public PostloanStrategyVersionVo pause(Long versionId, PostloanStrategyActionBo bo, String actor) {
        requireReason(bo);
        return detail(strategyService.pause(versionId, actor, bo.getReason()).getVersionId());
    }

    public PostloanStrategyVersionVo stop(Long versionId, PostloanStrategyActionBo bo, String actor) {
        requireReason(bo);
        return detail(strategyService.stop(versionId, actor, bo.getReason()).getVersionId());
    }

    /** 回滚仅创建新待审批版本。 */
    public PostloanStrategyVersionVo requestRollback(Long versionId, PostloanStrategyActionBo bo, String actor) {
        requireReason(bo);
        return detail(strategyService.rollback(versionId, actor, bo.getReason()).getVersionId());
    }

    /** 只读试算：不写事件、预警、动作、差异或生命周期。 */
    public PreviewResult preview(PostloanStrategyPreviewBo bo) {
        if (bo == null || StringUtils.isBlank(bo.getEventType())) {
            throw new ServiceException("试算事件类型不能为空");
        }
        LocalDateTime occurred = bo.getOccurredTime() == null ? LocalDateTime.now() : bo.getOccurredTime();
        String product = StringUtils.blankToDefault(bo.getEventProductCode(), "*");
        String group = StringUtils.blankToDefault(bo.getEventCustomerGroup(), "*");
        String stage = stage(bo.getOverdueDays() == null ? 0 : bo.getOverdueDays());
        Side champion = null;
        List<RiskPostloanStrategyVersion> published = versionMapper.selectPublished();
        if (published != null) {
            for (RiskPostloanStrategyVersion version : published) {
                if ("CHAMPION".equals(version.getReleaseMode()) && matches(version, product, group, stage,
                    occurred, bo.getBehaviorScore())) {
                    champion = side(version, bo);
                    break;
                }
            }
        }
        RiskPostloanStrategyVersion candidate = bo.getVersionId() == null ? unsaved(bo) : requiredVersion(bo.getVersionId());
        boolean candidateMatches = matches(candidate, product, group, stage, occurred, bo.getBehaviorScore());
        Side candidateSide = candidateMatches ? side(candidate, bo) : skippedSide(candidate, "路由范围或行为评分条件不匹配");
        boolean changed = champion == null || candidateSide == null || !Objects.equals(champion.level(), candidateSide.level())
            || !Objects.equals(champion.actions(), candidateSide.actions());
        return new PreviewResult(champion, candidateSide, changed, bo.getBehaviorScore() == null);
    }

    private Side side(RiskPostloanStrategyVersion version, PostloanStrategyPreviewBo event) {
        Map<String, Object> definition = codec.readMap(version.getDefinitionJson());
        PostloanPolicyEvaluator.Result result = evaluator.evaluate(definition, event.getEventType().toUpperCase(Locale.ROOT),
            Boolean.TRUE.equals(event.getLostContact()), event.getBehaviorScore());
        if (!result.eligible()) {
            return skippedSide(version, result.degradationReason());
        }
        return new Side(version.getVersionId(), version.getVersionNo(), version.getReleaseMode(),
            result.assessment().level(), result.assessment().riskScore(), result.actions(),
            result.missingBehaviorScore(), result.missingPath(), result.assessment().reason());
    }

    private Side skippedSide(RiskPostloanStrategyVersion version, String reason) {
        return new Side(version.getVersionId(), version.getVersionNo(), version.getReleaseMode(), null, null,
            List.of(), false, "SKIP", reason);
    }

    private RiskPostloanStrategyVersion unsaved(PostloanStrategyPreviewBo bo) {
        if (bo.getDefinition() == null) {
            throw new ServiceException("未保存试算必须提供结构化策略定义");
        }
        RiskPostloanStrategyVersion value = new RiskPostloanStrategyVersion();
        value.setVersionNo(StringUtils.blankToDefault(bo.getVersionNo(), "PREVIEW"));
        value.setReleaseMode(StringUtils.blankToDefault(bo.getReleaseMode(), "SHADOW"));
        value.setProductCode(StringUtils.blankToDefault(bo.getProductCode(), "*"));
        value.setOverdueStage(StringUtils.blankToDefault(bo.getOverdueStage(), "ALL"));
        value.setCustomerGroup(StringUtils.blankToDefault(bo.getCustomerGroup(), "*"));
        value.setMinBehaviorScore(bo.getMinBehaviorScore());
        value.setMaxBehaviorScore(bo.getMaxBehaviorScore());
        value.setEffectiveTime(bo.getEffectiveTime());
        value.setExpireTime(bo.getExpireTime());
        value.setDefinitionJson(codec.encode(bo.getDefinition()));
        return value;
    }

    private boolean matches(RiskPostloanStrategyVersion version, String product, String group, String stage,
                            LocalDateTime occurred, java.math.BigDecimal score) {
        if (version.getEffectiveTime() != null && occurred.isBefore(version.getEffectiveTime())) {
            return false;
        }
        if (version.getExpireTime() != null && !occurred.isBefore(version.getExpireTime())) {
            return false;
        }
        if (!wildcardOrEqual(version.getProductCode(), product) || !wildcardOrEqual(version.getCustomerGroup(), group)
            || !stageCovers(version.getOverdueStage(), stage)) {
            return false;
        }
        if ((version.getMinBehaviorScore() != null || version.getMaxBehaviorScore() != null) && score == null) {
            return false;
        }
        return (version.getMinBehaviorScore() == null || score.compareTo(version.getMinBehaviorScore()) >= 0)
            && (version.getMaxBehaviorScore() == null || score.compareTo(version.getMaxBehaviorScore()) <= 0);
    }

    private PostloanStrategyVersionVo enrich(RiskPostloanStrategyVersion version, RiskPostloanStrategy strategy,
                                             boolean detail) {
        PostloanStrategyVersionVo vo = strategyService.toVo(version, strategy);
        vo.setCurrentChampion(strategy != null && Objects.equals(strategy.getCurrentVersionId(), version.getVersionId()));
        vo.setStructuredDefinition(codec.isStructured(version.getDefinitionJson()));
        if (Boolean.TRUE.equals(vo.getStructuredDefinition())) {
            vo.setDecodedDefinition(codec.decodeStrict(version.getDefinitionJson()));
        }
        List<RiskPostloanStrategyVersion> published = versionMapper.selectPublished();
        if (published != null && !"CHAMPION".equals(version.getReleaseMode())) {
            vo.setDependentChampionVersionId(published.stream()
                .filter(item -> "CHAMPION".equals(item.getReleaseMode()) && "PUBLISHED".equals(item.getVersionStatus())
                    && routeCovers(item, version)).map(RiskPostloanStrategyVersion::getVersionId).findFirst().orElse(null));
        }
        if (detail) {
            List<RiskPostloanStrategyLifecycle> history = lifecycleMapper.selectList(QueryBuilder
                .lambda(RiskPostloanStrategyLifecycle.class).eq(RiskPostloanStrategyLifecycle::getVersionId,
                    version.getVersionId()).orderByDesc(RiskPostloanStrategyLifecycle::getOccurredTime).build());
            vo.setLifecycle(history == null ? List.of() : history);
            vo.setChampionChangeSummary(changeSummary(version, published));
        }
        return vo;
    }

    private Map<String, Object> changeSummary(RiskPostloanStrategyVersion candidate,
                                               List<RiskPostloanStrategyVersion> published) {
        Map<String, Object> summary = new LinkedHashMap<>();
        RiskPostloanStrategyVersion champion = published == null ? null : published.stream()
            .filter(item -> "CHAMPION".equals(item.getReleaseMode()) && "PUBLISHED".equals(item.getVersionStatus()))
            .filter(item -> Objects.equals(item.getStrategyId(), candidate.getStrategyId())).findFirst().orElse(null);
        if (champion == null) {
            summary.put("championVersionId", null);
            summary.put("changedFields", List.of("initialChampion"));
            return summary;
        }
        summary.put("championVersionId", champion.getVersionId());
        summary.put("championVersionNo", champion.getVersionNo());
        List<String> changed = new ArrayList<>();
        compare(changed, "releaseMode", champion.getReleaseMode(), candidate.getReleaseMode());
        compare(changed, "priority", champion.getPriority(), candidate.getPriority());
        compare(changed, "productCode", champion.getProductCode(), candidate.getProductCode());
        compare(changed, "overdueStage", champion.getOverdueStage(), candidate.getOverdueStage());
        compare(changed, "customerGroup", champion.getCustomerGroup(), candidate.getCustomerGroup());
        compare(changed, "minBehaviorScore", champion.getMinBehaviorScore(), candidate.getMinBehaviorScore());
        compare(changed, "maxBehaviorScore", champion.getMaxBehaviorScore(), candidate.getMaxBehaviorScore());
        compare(changed, "definitionJson", normalizedDefinition(champion), normalizedDefinition(candidate));
        summary.put("changedFields", changed);
        return summary;
    }

    private Object normalizedDefinition(RiskPostloanStrategyVersion version) {
        try {
            return codec.encode(codec.decodeStrict(version.getDefinitionJson()));
        } catch (RuntimeException exception) {
            return version.getDefinitionJson();
        }
    }

    private void compare(List<String> changes, String field, Object before, Object after) {
        if (!Objects.equals(before, after)) {
            changes.add(field);
        }
    }

    private boolean routeCovers(RiskPostloanStrategyVersion champion, RiskPostloanStrategyVersion target) {
        if (!textCovers(champion.getProductCode(), target.getProductCode())
            || !textCovers(champion.getCustomerGroup(), target.getCustomerGroup())) {
            return false;
        }
        return List.of("M0", "M1", "M2", "M3", "M4").stream()
            .filter(stage -> stageCovers(target.getOverdueStage(), stage))
            .allMatch(stage -> stageCovers(champion.getOverdueStage(), stage));
    }

    private boolean wildcardOrEqual(String configured, String actual) {
        String rule = StringUtils.blankToDefault(configured, "*").trim();
        return "*".equals(rule) || rule.isEmpty() || rule.equalsIgnoreCase(StringUtils.blankToDefault(actual, ""));
    }

    private boolean textCovers(String champion, String target) {
        String rule = StringUtils.blankToDefault(champion, "*").trim();
        return "*".equals(rule) || rule.isEmpty() || rule.equalsIgnoreCase(StringUtils.blankToDefault(target, ""));
    }

    private boolean stageCovers(String configured, String actual) {
        String rule = StringUtils.blankToDefault(configured, "ALL").trim().toUpperCase(Locale.ROOT);
        if ("ALL".equals(rule) || "*".equals(rule)) {
            return true;
        }
        return rule.endsWith("+") ? stageRank(actual) >= stageRank(rule.substring(0, rule.length() - 1))
            : rule.equalsIgnoreCase(actual);
    }

    private String stage(int days) {
        return days <= 0 ? "M0" : days <= 30 ? "M1" : days <= 60 ? "M2" : days <= 90 ? "M3" : "M4";
    }

    private int stageRank(String value) {
        return value != null && value.length() == 2 && value.toUpperCase(Locale.ROOT).matches("M[0-4]")
            ? value.charAt(1) - '0' : 0;
    }

    private void requireReason(PostloanStrategyActionBo bo) {
        if (bo == null || StringUtils.isBlank(bo.getReason())) {
            throw new ServiceException("贷后策略操作原因不能为空");
        }
    }

    private RiskPostloanStrategyVersion requiredVersion(Long versionId) {
        RiskPostloanStrategyVersion version = versionId == null ? null : versionMapper.selectById(versionId);
        if (version == null) {
            throw new ServiceException("贷后策略版本不存在: " + versionId);
        }
        return version;
    }

    /** 试算一侧结果。 */
    public record Side(Long versionId, String versionNo, String releaseMode, String level, java.math.BigDecimal riskScore,
                       List<String> actions, boolean missingBehaviorScore, String missingPath, String reason) {
    }

    /** 只读试算响应。 */
    public record PreviewResult(Side champion, Side candidate, boolean changed, boolean behaviorScoreMissing) {
    }
}

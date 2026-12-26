package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskModel;
import com.folypay.risk.domain.RiskModelVersion;
import com.folypay.risk.domain.RiskStrategy;
import com.folypay.risk.domain.RiskStrategyVersion;
import com.folypay.risk.domain.RiskVariable;
import com.folypay.risk.domain.RiskVariableSet;
import com.folypay.risk.domain.RiskVariableSetItem;
import com.folypay.risk.domain.RiskVariableVersion;
import com.folypay.risk.domain.bo.RiskVariableCatalogQuery;
import com.folypay.risk.domain.vo.RiskVariableCatalogItemVo;
import com.folypay.risk.domain.vo.RiskVariableDependencyVo;
import com.folypay.risk.domain.vo.RiskVariableImpactVo;
import com.folypay.risk.domain.vo.RiskVariableRetireImpactVo;
import com.folypay.risk.domain.vo.RiskVariableSimilarHintVo;
import com.folypay.risk.mapper.RiskModelMapper;
import com.folypay.risk.mapper.RiskModelVersionMapper;
import com.folypay.risk.mapper.RiskStrategyMapper;
import com.folypay.risk.mapper.RiskStrategyVersionMapper;
import com.folypay.risk.mapper.RiskVariableMapper;
import com.folypay.risk.mapper.RiskVariableSetItemMapper;
import com.folypay.risk.mapper.RiskVariableSetMapper;
import com.folypay.risk.mapper.RiskVariableVersionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 变量目录检索、相似变量复用提示与版本下线影响清单服务。
 */
@Service
@RequiredArgsConstructor
public class RiskVariableCatalogService {

    private static final Pattern HASH_TAG = Pattern.compile("#([\\p{L}\\p{N}_-]+)");
    private static final Pattern NAMED_TAGS = Pattern.compile("(?i)tags\\s*[:=]\\s*([^;|\\n]+)");
    private static final Set<String> LIVE_STRATEGY_STATUSES = Set.of("PUBLISHED", "APPROVED");
    private static final Set<String> LIVE_MODEL_STATUSES = Set.of("DEPLOYED", "CHALLENGER", "APPROVED");

    private final RiskVariableMapper variableMapper;
    private final RiskVariableVersionMapper variableVersionMapper;
    private final RiskVariableSetItemMapper variableSetItemMapper;
    private final RiskVariableSetMapper variableSetMapper;
    private final RiskStrategyVersionMapper strategyVersionMapper;
    private final RiskModelVersionMapper modelVersionMapper;
    private final IRiskVariableLineageService variableLineageService;

    @Autowired(required = false)
    private RiskStrategyMapper strategyMapper;
    @Autowired(required = false)
    private RiskModelMapper modelMapper;

    /** 按名称、口径、来源和标签检索变量目录。 */
    public List<RiskVariableCatalogItemVo> search(RiskVariableCatalogQuery query) {
        RiskVariableCatalogQuery actual = query == null ? new RiskVariableCatalogQuery() : query;
        String keyword = lower(actual.getKeyword());
        String name = lower(actual.getName());
        String definition = lower(actual.getDefinition());
        Set<String> requiredTags = normalizeTags(actual.getTags());
        int limit = clamp(actual.getLimit(), 50, 1, 200);
        List<RiskVariableCatalogItemVo> results = new ArrayList<>();
        for (RiskVariable variable : variables()) {
            List<String> tags = tags(variable.getRemark());
            String currentCalcLogic = "";
            boolean definitionMatched = definition.isEmpty()
                || lower(variable.getBusinessDefinition()).contains(definition);
            if (!definitionMatched && !definition.isEmpty()) {
                RiskVariableVersion version = currentVersion(variable);
                currentCalcLogic = version == null ? "" : lower(version.getCalcLogic());
                definitionMatched = currentCalcLogic.contains(definition);
            }
            if (!definitionMatched
                || !name.isEmpty() && !lower(variable.getVariableName()).contains(name)
                || !keyword.isEmpty() && !matchesKeyword(variable, tags, currentCalcLogic, keyword)
                || !equalsIgnoreCaseIfPresent(actual.getSourceType(), variable.getSourceType())
                || !containsIfPresent(variable.getSourceCode(), actual.getSourceCode())
                || !equalsIgnoreCaseIfPresent(actual.getDataType(), variable.getDataType())
                || !equalsIgnoreCaseIfPresent(actual.getVariableStatus(), variable.getVariableStatus())
                || !tagsMatch(tags, requiredTags)) {
                continue;
            }
            results.add(item(variable, tags));
            if (results.size() >= limit) {
                break;
            }
        }
        return results;
    }

    /** 创建相似变量时给出复用候选、相似度与匹配原因。 */
    public List<RiskVariableSimilarHintVo> similarHints(String variableName, String businessDefinition,
                                                        String sourceType, String sourceCode, String calcLogic,
                                                        Integer limit) {
        Set<String> nameTokens = tokens(variableName);
        Set<String> definitionTokens = tokens(businessDefinition);
        Set<String> calcTokens = tokens(calcLogic);
        int max = clamp(limit, 5, 1, 20);
        if (nameTokens.isEmpty() && definitionTokens.isEmpty() && calcTokens.isEmpty()) {
            return List.of();
        }
        List<RiskVariableSimilarHintVo> hints = new ArrayList<>();
        for (RiskVariable variable : variables()) {
            RiskVariableVersion version = currentVersion(variable);
            String currentCalc = version == null ? "" : version.getCalcLogic();
            double nameSimilarity = jaccard(nameTokens, tokens(variable.getVariableName()));
            double definitionSimilarity = jaccard(definitionTokens, tokens(variable.getBusinessDefinition()));
            double calcSimilarity = jaccard(calcTokens, tokens(currentCalc));
            boolean sameSourceType = equalsIgnoreCaseIfPresent(sourceType, variable.getSourceType());
            boolean sameSourceCode = containsIfPresent(variable.getSourceCode(), sourceCode)
                && StringUtils.isNotBlank(sourceType) && StringUtils.isNotBlank(sourceCode);
            List<String> reasons = new ArrayList<>();
            if (nameSimilarity >= 0.25D) {
                reasons.add("NAME_SIMILAR");
            }
            if (definitionSimilarity >= 0.25D) {
                reasons.add("DEFINITION_SIMILAR");
            }
            if (calcSimilarity >= 0.25D) {
                reasons.add("CALC_LOGIC_SIMILAR");
            }
            if (sameSourceType && sameSourceCode) {
                reasons.add("SAME_SOURCE");
            }
            double score = nameSimilarity * 0.3D + definitionSimilarity * 0.4D + calcSimilarity * 0.25D
                + (sameSourceType ? 0.05D : 0D) + (sameSourceCode ? 0.1D : 0D);
            if (reasons.isEmpty() || score < 0.1D) {
                continue;
            }
            hints.add(new RiskVariableSimilarHintVo(variable.getVariableCode(), variable.getVariableName(),
                variable.getBusinessDefinition(), variable.getSourceType(), variable.getSourceCode(),
                variable.getCurrentVersion(), currentCalc,
                BigDecimal.valueOf(score * 100D).setScale(2, RoundingMode.HALF_UP), reasons));
        }
        hints.sort(Comparator.comparing(RiskVariableSimilarHintVo::similarityScore).reversed()
            .thenComparing(RiskVariableSimilarHintVo::variableCode));
        return hints.size() > max ? List.copyOf(hints.subList(0, max)) : List.copyOf(hints);
    }

    /** 查询指定变量版本的下线影响清单及是否可安全下线。 */
    public RiskVariableRetireImpactVo retireImpact(String variableCode, String variableVersion) {
        if (StringUtils.isBlank(variableCode)) {
            throw new ServiceException("变量编码不能为空");
        }
        RiskVariable variable = variableMapper.selectByCode(variableCode);
        if (variable == null) {
            throw new ServiceException("变量不存在: " + variableCode);
        }
        String versionNo = StringUtils.isBlank(variableVersion) ? variable.getCurrentVersion() : variableVersion;
        if (StringUtils.isBlank(versionNo)) {
            throw new ServiceException("变量没有可下线的版本: " + variableCode);
        }
        RiskVariableVersion version = variableVersionMapper.selectByVersion(variable.getVariableId(), versionNo);
        if (version == null) {
            throw new ServiceException("变量版本不存在: " + variableCode + ":" + versionNo);
        }
        List<RiskVariableSetItem> items = variableSetItemMapper.selectByVariableVersionId(
            version.getVariableVersionId());
        if (items == null) {
            items = List.of();
        }
        List<RiskVariableDependencyVo> variableSets = new ArrayList<>();
        List<RiskVariableDependencyVo> strategies = new ArrayList<>();
        List<RiskVariableDependencyVo> models = new ArrayList<>();
        List<String> blockers = new ArrayList<>();
        Set<Long> loadedSetIds = new LinkedHashSet<>();
        for (RiskVariableSetItem item : items) {
            if (item.getVariableSetId() == null || !loadedSetIds.add(item.getVariableSetId())) {
                continue;
            }
            RiskVariableSet set = variableSetMapper.selectById(item.getVariableSetId());
            if (set == null) {
                continue;
            }
            variableSets.add(new RiskVariableDependencyVo("VARIABLE_SET", set.getSetCode(), set.getVersionNo()));
            if ("PUBLISHED".equalsIgnoreCase(set.getVersionStatus())) {
                blockers.add("VARIABLE_SET:" + set.getSetCode() + ":" + set.getVersionNo() + "(PUBLISHED)");
            }
            for (RiskStrategyVersion strategyVersion : safeList(strategyVersionMapper.selectByVariableSet(
                set.getVariableSetId(), set.getVersionNo()))) {
                String code = strategyCode(strategyVersion.getStrategyId());
                strategies.add(new RiskVariableDependencyVo("STRATEGY", code, strategyVersion.getVersionNo()));
                if (LIVE_STRATEGY_STATUSES.contains(upper(strategyVersion.getVersionStatus()))) {
                    blockers.add("STRATEGY:" + code + ":" + strategyVersion.getVersionNo() + "("
                        + strategyVersion.getVersionStatus() + ")");
                }
            }
            for (RiskModelVersion modelVersion : safeList(modelVersionMapper.selectByVariableSet(
                set.getVariableSetId(), set.getVersionNo()))) {
                String code = modelCode(modelVersion.getModelId());
                models.add(new RiskVariableDependencyVo("MODEL", code, modelVersion.getVersionNo()));
                if (LIVE_MODEL_STATUSES.contains(upper(modelVersion.getVersionStatus()))) {
                    blockers.add("MODEL:" + code + ":" + modelVersion.getVersionNo() + "("
                        + modelVersion.getVersionStatus() + ")");
                }
            }
        }
        RiskVariableImpactVo impact = variableLineageService.queryDownstreamImpact(variableCode);
        List<RiskVariableDependencyVo> downstream = impact == null ? List.of() : impact.downstreamVariables();
        return new RiskVariableRetireImpactVo(variableCode, versionNo, version.getVariableVersionId(),
            downstream, variableSets, strategies, models, blockers, blockers.isEmpty());
    }

    private List<RiskVariable> variables() {
        List<RiskVariable> variables = variableMapper.selectList(
            QueryBuilder.lambda(RiskVariable.class).orderByAsc(RiskVariable::getVariableId).build());
        return variables == null ? List.of() : variables;
    }

    private RiskVariableVersion currentVersion(RiskVariable variable) {
        if (variable.getVariableId() == null || StringUtils.isBlank(variable.getCurrentVersion())) {
            return null;
        }
        return variableVersionMapper.selectByVersion(variable.getVariableId(), variable.getCurrentVersion());
    }

    private RiskVariableCatalogItemVo item(RiskVariable variable, List<String> tags) {
        return new RiskVariableCatalogItemVo(variable.getVariableId(), variable.getVariableCode(),
            variable.getVariableName(), variable.getBusinessDefinition(), variable.getDataType(), variable.getUnit(),
            variable.getSourceType(), variable.getSourceCode(), variable.getCurrentVersion(),
            variable.getVariableStatus(), variable.getSensitiveLevel(), tags, variable.getRemark());
    }

    private boolean matchesKeyword(RiskVariable variable, List<String> tags, String calcLogic, String keyword) {
        return lower(variable.getVariableCode()).contains(keyword)
            || lower(variable.getVariableName()).contains(keyword)
            || lower(variable.getBusinessDefinition()).contains(keyword)
            || lower(variable.getSourceType()).contains(keyword)
            || lower(variable.getSourceCode()).contains(keyword)
            || lower(variable.getRemark()).contains(keyword)
            || calcLogic.contains(keyword)
            || tags.stream().anyMatch(tag -> tag.contains(keyword));
    }

    private List<String> tags(String remark) {
        if (StringUtils.isBlank(remark)) {
            return List.of();
        }
        Set<String> result = new LinkedHashSet<>();
        Matcher hashMatcher = HASH_TAG.matcher(remark);
        while (hashMatcher.find()) {
            result.add(hashMatcher.group(1).trim());
        }
        Matcher namedMatcher = NAMED_TAGS.matcher(remark);
        while (namedMatcher.find()) {
            for (String value : namedMatcher.group(1).split("[,，、\\s]+")) {
                String tag = value.trim();
                if (tag.startsWith("#")) {
                    tag = tag.substring(1).trim();
                }
                if (StringUtils.isNotBlank(tag)) {
                    result.add(tag);
                }
            }
        }
        if (result.isEmpty()) {
            String trimmed = remark.trim();
            if (trimmed.startsWith("tags:") || trimmed.startsWith("tags=")) {
                for (String value : trimmed.substring(5).split("[,，、\\s]+")) {
                    if (StringUtils.isNotBlank(value)) {
                        result.add(value.trim());
                    }
                }
            }
        }
        return List.copyOf(result);
    }

    private Set<String> normalizeTags(List<String> raw) {
        Set<String> result = new LinkedHashSet<>();
        if (raw == null) {
            return result;
        }
        for (String entry : raw) {
            if (entry == null) {
                continue;
            }
            for (String token : entry.split("[,，、\\s]+")) {
                if (StringUtils.isNotBlank(token)) {
                    result.add(token.trim().toLowerCase(Locale.ROOT));
                }
            }
        }
        return result;
    }

    private boolean tagsMatch(List<String> tags, Set<String> requiredTags) {
        if (requiredTags.isEmpty()) {
            return true;
        }
        Set<String> actual = new LinkedHashSet<>();
        for (String tag : tags) {
            actual.add(tag.toLowerCase(Locale.ROOT));
        }
        return actual.containsAll(requiredTags);
    }

    private Set<String> tokens(String text) {
        Set<String> tokens = new LinkedHashSet<>();
        if (StringUtils.isBlank(text)) {
            return tokens;
        }
        String normalized = text.toLowerCase(Locale.ROOT).trim();
        for (String word : normalized.split("[\\p{Punct}\\s]+")) {
            if (word.isEmpty()) {
                continue;
            }
            tokens.add(word);
            if (word.codePointCount(0, word.length()) > 2) {
                int[] codePoints = word.codePoints().toArray();
                for (int index = 0; index + 1 < codePoints.length; index++) {
                    tokens.add(new String(codePoints, index, 2));
                }
            }
        }
        return tokens;
    }

    private double jaccard(Set<String> left, Set<String> right) {
        if (left.isEmpty() || right.isEmpty()) {
            return 0D;
        }
        Set<String> intersection = new LinkedHashSet<>(left);
        intersection.retainAll(right);
        Set<String> union = new LinkedHashSet<>(left);
        union.addAll(right);
        return union.isEmpty() ? 0D : (double) intersection.size() / union.size();
    }

    private boolean equalsIgnoreCaseIfPresent(String expected, String actual) {
        return StringUtils.isBlank(expected) || expected.equalsIgnoreCase(StringUtils.blankToDefault(actual, ""));
    }

    private boolean containsIfPresent(String actual, String expected) {
        return StringUtils.isBlank(expected) || lower(actual).contains(lower(expected));
    }

    private String strategyCode(Long strategyId) {
        RiskStrategy strategy = strategyMapper == null || strategyId == null ? null
            : strategyMapper.selectById(strategyId);
        return strategy == null || StringUtils.isBlank(strategy.getStrategyCode()) ? String.valueOf(strategyId)
            : strategy.getStrategyCode();
    }

    private String modelCode(Long modelId) {
        RiskModel model = modelMapper == null || modelId == null ? null : modelMapper.selectById(modelId);
        return model == null || StringUtils.isBlank(model.getModelCode()) ? String.valueOf(modelId)
            : model.getModelCode();
    }

    private <T> List<T> safeList(List<T> values) {
        return values == null ? List.of() : values;
    }

    private String lower(String value) {
        return StringUtils.blankToDefault(value, "").toLowerCase(Locale.ROOT);
    }

    private String upper(String value) {
        return StringUtils.blankToDefault(value, "").toUpperCase(Locale.ROOT);
    }

    private int clamp(Integer value, int defaultValue, int min, int max) {
        int actual = value == null ? defaultValue : value;
        return Math.max(min, Math.min(max, actual));
    }
}

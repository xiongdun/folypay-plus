package com.folypay.risk.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.domain.RiskListFeatureWide;
import com.folypay.risk.domain.RiskListHitFact;
import com.folypay.risk.domain.RiskListInstitutionDim;
import com.folypay.risk.mapper.RiskListFeatureWideMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 名单特征宽表与版本化评分：按来源可信度 × 严重度 × 时间衰减 × 产品相似度计算综合评分和 A-E 等级，
 * 并输出分层窗口计数、最近命中天数与逐项构成明细。
 */
@RequiredArgsConstructor
@Service
public class RiskListFeatureScoringService {

    public static final String LIST_SCORE_V1 = "V1";
    public static final String LIST_SCORE_V2 = "V2";

    private static final BigDecimal UNKNOWN_CREDIBILITY = new BigDecimal("0.300000");

    private static final BigDecimal UNKNOWN_PRODUCT_SIMILARITY = new BigDecimal("0.350000");

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private static final Map<String, RiskListScoreResult.ScoreWeights> WEIGHTS = Map.of(
        LIST_SCORE_V1, new RiskListScoreResult.ScoreWeights(LIST_SCORE_V1,
            new BigDecimal("0.35"), new BigDecimal("0.35"), new BigDecimal("0.20"), new BigDecimal("0.10"), 90,
            new BigDecimal("15"), new BigDecimal("30"), new BigDecimal("50"), new BigDecimal("70")),
        LIST_SCORE_V2, new RiskListScoreResult.ScoreWeights(LIST_SCORE_V2,
            new BigDecimal("0.30"), new BigDecimal("0.40"), new BigDecimal("0.20"), new BigDecimal("0.10"), 60,
            new BigDecimal("12"), new BigDecimal("33"), new BigDecimal("48"), new BigDecimal("68")));

    private static final Map<String, BigDecimal> SEVERITY_SCORES = Map.of(
        "CRITICAL", new BigDecimal("1.00"),
        "HIGH", new BigDecimal("0.80"),
        "MEDIUM", new BigDecimal("0.50"),
        "LOW", new BigDecimal("0.25"));

    private static final Map<String, BigDecimal> TYPE_SEVERITY = Map.of(
        "CURRENT_OVERDUE", new BigDecimal("1.00"),
        "OVERDUE", new BigDecimal("0.90"),
        "APPLICATION", new BigDecimal("0.50"),
        "DISBURSEMENT", new BigDecimal("0.40"),
        "QUERY", new BigDecimal("0.35"));

    private static final Map<String, Integer> SEVERITY_RANK = Map.of(
        "LOW", 1, "MEDIUM", 2, "HIGH", 3, "CRITICAL", 4);

    private final RiskListHitFactService hitFactService;
    private final RiskListDimensionService dimensionService;
    private final RiskListFeatureWideMapper featureWideMapper;
    private final JsonMapper jsonMapper;

    public RiskListScoreResult.ScoreWeights weights(String scoringVersion) {
        String normalized = StringUtils.isBlank(scoringVersion) ? LIST_SCORE_V1
            : scoringVersion.trim().toUpperCase(Locale.ROOT);
        if (normalized.startsWith("LIST_SCORE_")) {
            normalized = normalized.substring("LIST_SCORE_".length());
        }
        RiskListScoreResult.ScoreWeights weights = WEIGHTS.get(normalized);
        if (weights == null) {
            throw new ServiceException("不支持的名单评分版本: " + scoringVersion);
        }
        return weights;
    }

    /**
     * 按固定版本计算并持久化名单特征宽表；同一主体、快照时点与评分版本幂等返回既有结果。
     */
    public RiskListScoreResult evaluateAndPersist(String subjectType, String subjectHash,
                                                  String currentProductCode, LocalDateTime snapshotTime,
                                                  String scoringVersion) {
        if (StringUtils.isBlank(subjectType) || StringUtils.isBlank(subjectHash)) {
            throw new ServiceException("名单评分缺少主体类型或主体哈希");
        }
        if (snapshotTime == null) {
            throw new ServiceException("名单评分缺少快照时点");
        }
        String normalizedType = subjectType.trim().toUpperCase(Locale.ROOT);
        RiskListScoreResult.ScoreWeights weights = weights(scoringVersion);
        RiskListFeatureWide existing = featureWideMapper.selectByUnique(normalizedType, subjectHash, snapshotTime,
            weights.version());
        if (existing != null) {
            return new RiskListScoreResult(existing, weights.version(), existing.getListLevel(), weights);
        }
        List<RiskListHitFact> hits = hitFactService.queryBySubject(normalizedType, subjectHash, snapshotTime);
        RiskListFeatureWide feature = score(normalizedType, subjectHash, currentProductCode, snapshotTime, weights,
            hits);
        feature.setFeatureId(IdWorker.getId());
        LocalDateTime now = LocalDateTime.now();
        feature.setCreateTime(now);
        feature.setUpdateTime(now);
        feature.setDelFlag("0");
        try {
            if (featureWideMapper.insert(feature) <= 0) {
                throw new ServiceException("名单特征宽表保存失败");
            }
        } catch (DuplicateKeyException exception) {
            RiskListFeatureWide concurrent = featureWideMapper.selectByUnique(normalizedType, subjectHash,
                snapshotTime, weights.version());
            if (concurrent == null) {
                throw new ServiceException("名单特征唯一键冲突", exception);
            }
            feature = concurrent;
        }
        return new RiskListScoreResult(feature, weights.version(), feature.getListLevel(), weights);
    }

    public RiskListFeatureWide latestFeature(String subjectType, String subjectHash, LocalDateTime asOf,
                                             String scoringVersion) {
        if (StringUtils.isBlank(subjectType) || StringUtils.isBlank(subjectHash) || asOf == null) {
            return null;
        }
        String version = StringUtils.isBlank(scoringVersion) ? null : weights(scoringVersion).version();
        return featureWideMapper.selectLatestAsOf(subjectType.trim().toUpperCase(Locale.ROOT), subjectHash, asOf,
            version);
    }

    /**
     * 将宽表映射为策略可读变量：listScore、listLevel、tier*HitCount、recentHitDays、maxSeverity。
     */
    public Map<String, Object> variables(RiskListFeatureWide feature) {
        Map<String, Object> values = new LinkedHashMap<>();
        if (feature == null) {
            return values;
        }
        values.put("listScore", feature.getRawScore());
        values.put("listLevel", feature.getListLevel());
        values.put("listTier1HitCount", feature.getTier1HitCount());
        values.put("listTier2HitCount", feature.getTier2HitCount());
        values.put("listTier3HitCount", feature.getTier3HitCount());
        values.put("listRecentHitDays", feature.getRecentHitDays());
        values.put("listMaxSeverity", feature.getMaxSeverity());
        values.put("tier1HitCount", feature.getTier1HitCount());
        values.put("tier2HitCount", feature.getTier2HitCount());
        values.put("tier3HitCount", feature.getTier3HitCount());
        values.put("recentHitDays", feature.getRecentHitDays());
        values.put("maxSeverity", feature.getMaxSeverity());
        return values;
    }

    private RiskListFeatureWide score(String subjectType, String subjectHash, String currentProductCode,
                                      LocalDateTime snapshotTime, RiskListScoreResult.ScoreWeights weights,
                                      List<RiskListHitFact> hits) {
        List<Map<String, Object>> details = new ArrayList<>();
        int[] tiers = new int[3];
        BigDecimal rawTotal = BigDecimal.ZERO;
        BigDecimal maxCredibility = null;
        BigDecimal similaritySum = BigDecimal.ZERO;
        int similarityCount = 0;
        int recentDays = Integer.MAX_VALUE;
        String maxSeverity = "";
        int maxSeverityRank = 0;
        for (RiskListHitFact hit : hits) {
            if (!"ACTIVE".equalsIgnoreCase(StringUtils.blankToDefault(hit.getHitStatus(), ""))) {
                continue;
            }
            if (hit.getHitTime() == null || hit.getHitTime().isAfter(snapshotTime)) {
                continue;
            }
            RiskListInstitutionDim institution = dimensionService.institutionByCode(hit.getInstitutionCode());
            BigDecimal credibility = institution == null || institution.getCredibilityScore() == null
                ? UNKNOWN_CREDIBILITY : institution.getCredibilityScore();
            String institutionLevel = institution == null
                ? "UNKNOWN" : StringUtils.blankToDefault(institution.getInstitutionLevel(), "UNKNOWN");
            BigDecimal similarity = StringUtils.isBlank(hit.getProductCode()) ? UNKNOWN_PRODUCT_SIMILARITY
                : dimensionService.productSimilarity(currentProductCode, hit.getProductCode());
            if (similarity == null) {
                similarity = UNKNOWN_PRODUCT_SIMILARITY;
            }
            String severity = severityOf(hit);
            BigDecimal severityScore = SEVERITY_SCORES.getOrDefault(severity, new BigDecimal("0.30"));
            double ageDays = Math.max(0D, Duration.between(hit.getHitTime(), snapshotTime).toSeconds() / 86400D);
            BigDecimal decay = BigDecimal.valueOf(Math.pow(0.5D, ageDays / Math.max(1, weights.halfLifeDays())))
                .setScale(6, RoundingMode.HALF_UP);
            BigDecimal points = HUNDRED.multiply(credibility).multiply(severityScore).multiply(decay)
                .multiply(similarity).setScale(6, RoundingMode.HALF_UP);
            rawTotal = rawTotal.add(points);
            int floorDays = (int) Math.floor(ageDays);
            recentDays = Math.min(recentDays, floorDays);
            if (maxCredibility == null || credibility.compareTo(maxCredibility) > 0) {
                maxCredibility = credibility;
            }
            similaritySum = similaritySum.add(similarity);
            similarityCount++;
            int rank = SEVERITY_RANK.getOrDefault(severity, 0);
            if (rank > maxSeverityRank) {
                maxSeverityRank = rank;
                maxSeverity = severity;
            }
            int tier;
            if (credibility.compareTo(new BigDecimal("0.75")) >= 0 && ageDays <= 180D) {
                tier = 1;
            } else if (credibility.compareTo(new BigDecimal("0.45")) >= 0) {
                tier = 2;
            } else {
                tier = 3;
            }
            tiers[tier - 1]++;
            Map<String, Object> detail = new LinkedHashMap<>();
            detail.put("hitFactId", hit.getHitFactId());
            detail.put("hitType", hit.getHitType());
            detail.put("hitStatus", hit.getHitStatus());
            detail.put("institutionCode", hit.getInstitutionCode());
            detail.put("institutionLevel", institutionLevel);
            detail.put("credibility", scale(credibility));
            detail.put("severity", severity);
            detail.put("severityScore", severityScore);
            detail.put("ageDays", BigDecimal.valueOf(ageDays).setScale(4, RoundingMode.HALF_UP));
            detail.put("decay", decay);
            detail.put("productSimilarity", scale(similarity));
            detail.put("tier", tier);
            detail.put("points", points);
            details.add(detail);
        }
        BigDecimal rawScore = rawTotal.min(HUNDRED).setScale(6, RoundingMode.HALF_UP);
        String level = levelOf(rawScore, weights);
        BigDecimal avgSimilarity = similarityCount == 0 ? null
            : similaritySum.divide(BigDecimal.valueOf(similarityCount), 6, RoundingMode.HALF_UP);
        RiskListFeatureWide feature = new RiskListFeatureWide();
        feature.setSubjectType(subjectType);
        feature.setSubjectHash(subjectHash);
        feature.setSnapshotTime(snapshotTime);
        feature.setScoringVersion(weights.version());
        feature.setTier1HitCount(tiers[0]);
        feature.setTier2HitCount(tiers[1]);
        feature.setTier3HitCount(tiers[2]);
        feature.setRecentHitDays(recentDays == Integer.MAX_VALUE ? null : recentDays);
        feature.setMaxSeverity(maxSeverity);
        feature.setInstitutionCredibility(maxCredibility == null ? null : scale(maxCredibility));
        feature.setProductSimilarity(avgSimilarity);
        feature.setRawScore(rawScore);
        feature.setListLevel(level);
        feature.setDetailJson(buildDetailJson(weights, rawScore, level, details));
        feature.setRemark("TOTAL_HITS=" + details.size());
        return feature;
    }

    private String buildDetailJson(RiskListScoreResult.ScoreWeights weights, BigDecimal rawScore, String level,
                                   List<Map<String, Object>> details) {
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("scoringVersion", weights.version());
        detail.put("rawScore", rawScore);
        detail.put("listLevel", level);
        Map<String, Object> weightMap = new LinkedHashMap<>();
        weightMap.put("institutionWeight", weights.institutionWeight());
        weightMap.put("severityWeight", weights.severityWeight());
        weightMap.put("recencyWeight", weights.recencyWeight());
        weightMap.put("productWeight", weights.productWeight());
        weightMap.put("halfLifeDays", weights.halfLifeDays());
        detail.put("weights", weightMap);
        Map<String, Object> thresholds = new LinkedHashMap<>();
        thresholds.put("A", weights.levelAMax());
        thresholds.put("B", weights.levelBMax());
        thresholds.put("C", weights.levelCMax());
        thresholds.put("D", weights.levelDMax());
        detail.put("levelThresholds", thresholds);
        detail.put("hits", details);
        return jsonMapper.writeValueAsString(detail);
    }

    private String severityOf(RiskListHitFact hit) {
        String severity = StringUtils.blankToDefault(hit.getSeverity(), "").trim().toUpperCase(Locale.ROOT);
        if (!severity.isEmpty() && SEVERITY_SCORES.containsKey(severity)) {
            return severity;
        }
        String hitType = StringUtils.blankToDefault(hit.getHitType(), "").trim().toUpperCase(Locale.ROOT);
        if ("CURRENT_OVERDUE".equals(hitType)) {
            return "CRITICAL";
        }
        if ("OVERDUE".equals(hitType)) {
            return "HIGH";
        }
        if ("APPLICATION".equals(hitType)) {
            return "MEDIUM";
        }
        return "LOW";
    }

    private String levelOf(BigDecimal rawScore, RiskListScoreResult.ScoreWeights weights) {
        if (rawScore.compareTo(weights.levelAMax()) < 0) {
            return "A";
        }
        if (rawScore.compareTo(weights.levelBMax()) < 0) {
            return "B";
        }
        if (rawScore.compareTo(weights.levelCMax()) < 0) {
            return "C";
        }
        if (rawScore.compareTo(weights.levelDMax()) < 0) {
            return "D";
        }
        return "E";
    }

    private BigDecimal scale(BigDecimal value) {
        return value.setScale(6, RoundingMode.HALF_UP);
    }
}

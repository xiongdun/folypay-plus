package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.domain.RiskListFeatureWide;
import com.folypay.risk.domain.RiskListHitFact;
import com.folypay.risk.domain.RiskListInstitutionDim;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 单笔名单动作解释：按决策时点还原命中来源、机构层级、状态、时间、严重度、
 * 评分等级、权重版本与动作矩阵触发结果。
 */
@RequiredArgsConstructor
@Service
public class RiskListExplanationService {

    private final RiskListHitFactService hitFactService;
    private final RiskListFeatureScoringService featureScoringService;
    private final RiskListActionMatrixService actionMatrixService;
    private final RiskListDimensionService dimensionService;

    public RiskListExplanation explain(String subjectType, String subjectHash, LocalDateTime decisionTime,
                                       String productType, boolean currentOverdue, boolean confirmedFraud,
                                       BigDecimal amount) {
        if (StringUtils.isBlank(subjectType) || StringUtils.isBlank(subjectHash)) {
            throw new ServiceException("单笔名单解释缺少主体类型或主体哈希");
        }
        if (decisionTime == null) {
            throw new ServiceException("单笔名单解释缺少决策时点");
        }
        String normalizedType = subjectType.trim().toUpperCase(Locale.ROOT);
        List<RiskListHitFact> hits = hitFactService.queryBySubject(normalizedType, subjectHash, decisionTime);
        RiskListFeatureWide feature = featureScoringService.latestFeature(normalizedType, subjectHash, decisionTime,
            null);
        if (feature == null) {
            throw new ServiceException("未找到名单评分特征，无法解释单笔名单动作");
        }
        ListActionDecision decision = actionMatrixService.evaluate(feature, productType, currentOverdue,
            confirmedFraud, amount);
        RiskListScoreResult.ScoreWeights weights = featureScoringService.weights(feature.getScoringVersion());
        List<ListHitExplanation> hitExplanations = new ArrayList<>();
        for (RiskListHitFact hit : hits) {
            RiskListInstitutionDim institution = dimensionService.institutionByCode(hit.getInstitutionCode());
            String level = institution == null || StringUtils.isBlank(institution.getInstitutionLevel())
                ? "UNKNOWN" : institution.getInstitutionLevel();
            String name = institution == null ? null : institution.getInstitutionName();
            hitExplanations.add(new ListHitExplanation(hit.getHitFactId(), hit.getSourceType(), hit.getSourceRef(),
                hit.getInstitutionCode(), name, level, hit.getHitType(), hit.getHitStatus(), hit.getHitTime(),
                hit.getAvailableTime(), hit.getSeverity(), hit.getProductCode(), hit.getOverdueDays(),
                hit.getAmount(), hit.getCurrency()));
        }
        return new RiskListExplanation(normalizedType, subjectHash, decisionTime,
            StringUtils.blankToDefault(productType, "UNKNOWN").trim().toUpperCase(Locale.ROOT),
            feature.getFeatureId(), weights.version(), weights, feature.getListLevel(), feature.getRawScore(),
            feature.getTier1HitCount(), feature.getTier2HitCount(), feature.getTier3HitCount(),
            feature.getRecentHitDays(), feature.getMaxSeverity(), decision.actions(), decision.primaryAction(),
            decision.rejectCandidate(), decision.allowHardReject(), decision.reason(), decision.evidenceVersion(),
            hitExplanations);
    }
}

package com.folypay.risk.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.api.domain.RemoteRiskSuggestion;
import com.folypay.risk.config.properties.RiskOperationsProperties;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskSample;
import com.folypay.risk.domain.RiskSampleLabel;
import com.folypay.risk.domain.bo.BatchReplayQueryBo;
import com.folypay.risk.domain.vo.BatchReplayDiffSampleVo;
import com.folypay.risk.domain.vo.BatchReplayReportVo;
import com.folypay.risk.domain.vo.DecisionReplayReportVo;
import com.folypay.risk.mapper.RiskDecisionMapper;
import com.folypay.risk.mapper.RiskSampleLabelMapper;
import com.folypay.risk.mapper.RiskSampleMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * 隔离环境历史批量回放：只读取既有决策证据、历史快照与历史制品，
 * 不调用当前外部变量/名单提供者、不写入生产决策表，输出版本候选差异与贷后表现。
 */
@Service
@RequiredArgsConstructor
public class BatchReplayService {

    private final RiskDecisionMapper decisionMapper;
    private final DecisionReplayService replayService;
    private final RiskSampleMapper sampleMapper;
    private final RiskSampleLabelMapper labelMapper;
    private final RiskOperationsProperties properties;

    public BatchReplayReportVo replay(BatchReplayQueryBo bo) {
        BatchReplayQueryBo query = bo == null ? new BatchReplayQueryBo() : bo;
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime to = query.getToDecisionTime() == null ? now : query.getToDecisionTime();
        LocalDateTime from = query.getFromDecisionTime() == null ? to.minusDays(7) : query.getFromDecisionTime();
        if (!from.isBefore(to)) {
            throw new ServiceException("回放开始时间必须早于结束时间");
        }
        boolean hasCandidateStrategy = StringUtils.isNotBlank(query.getCandidateStrategyVersion())
            || StringUtils.isNotBlank(query.getCandidateStrategyDefinitionJson());
        if (hasCandidateStrategy && StringUtils.isBlank(query.getCandidateStrategyDefinitionJson())) {
            throw new ServiceException("候选策略回放必须提供候选策略定义");
        }
        DecisionReplayService.CandidateModelReplay candidateModel = StringUtils.isBlank(query.getCandidateModelConfigJson())
            ? null : new DecisionReplayService.CandidateModelReplay(query.getCandidateModelCode(),
            query.getCandidateModelVersion(), query.getCandidateModelType(), query.getCandidateModelConfigJson(),
            query.getCandidateModelEngineVersion());
        int limit = query.getLimit() == null ? 50 : query.getLimit();
        int maxLimit = properties == null ? 200 : Math.max(1, properties.getReplayBatchLimit());
        if (limit <= 0 || limit > maxLimit) {
            throw new ServiceException("批量回放数量必须在1到" + maxLimit + "之间");
        }
        List<RiskDecision> decisions = decisionMapper.selectList(Wrappers.<RiskDecision>lambdaQuery()
            .orderByAsc(RiskDecision::getDecisionId));
        List<RiskDecision> scoped = new ArrayList<>();
        if (decisions != null) {
            for (RiskDecision decision : decisions) {
                if (decision == null) {
                    continue;
                }
                LocalDateTime time = decision.getDecisionTime() != null ? decision.getDecisionTime()
                    : decision.getRequestTime();
                if (time == null || time.isBefore(from) || time.isAfter(to)) {
                    continue;
                }
                if (query.getProductId() != null && !query.getProductId().equals(decision.getProductId())) {
                    continue;
                }
                if (StringUtils.isNotBlank(query.getChannel()) && !query.getChannel().trim().equals(decision.getChannel())) {
                    continue;
                }
                if (StringUtils.isNotBlank(query.getStrategyVersion())
                    && !query.getStrategyVersion().trim().equals(decision.getStrategyVersion())) {
                    continue;
                }
                scoped.add(decision);
            }
        }
        scoped.sort(Comparator.comparing(RiskDecision::getDecisionId));
        if (scoped.size() > limit) {
            scoped = new ArrayList<>(scoped.subList(0, limit));
        }
        Map<Long, PostloanState> postloanByDecision = postloanStates(scoped, now);
        BatchReplayReportVo vo = new BatchReplayReportVo();
        vo.setReplayMode("ISOLATED_HISTORICAL");
        vo.setExternalDataQueried(false);
        vo.setProductionAffected(false);
        vo.setFromDecisionTime(from);
        vo.setToDecisionTime(to);
        vo.setCandidateStrategyVersion(StringUtils.blankToDefault(query.getCandidateStrategyVersion(), ""));
        vo.setCandidateModelVersion(candidateModel == null ? ""
            : StringUtils.blankToDefault(candidateModel.modelVersion(), ""));
        long originalPass = 0;
        long replayedPass = 0;
        long mature = 0;
        long bad = 0;
        for (RiskDecision decision : scoped) {
            DecisionReplayReportVo report = candidateModel != null || hasCandidateStrategy
                ? replayService.replayCandidate(decision.getDecisionId(), query.getCandidateStrategyVersion(),
                query.getCandidateStrategyDefinitionJson(), candidateModel)
                : replayService.replay(decision.getDecisionId());
            PostloanState postloan = postloanByDecision.getOrDefault(decision.getDecisionId(),
                new PostloanState(false, null, "IMMATURE"));
            if (postloan.mature()) {
                mature++;
                if (Boolean.TRUE.equals(postloan.bad())) {
                    bad++;
                }
            }
            BatchReplayDiffSampleVo sample = diffSample(report, postloan);
            String original = StringUtils.blankToDefault(sample.getOriginalResult(), "");
            String replayed = StringUtils.blankToDefault(sample.getReplayedResult(), "");
            if ("PASS".equalsIgnoreCase(original)) {
                originalPass++;
            }
            if ("PASS".equalsIgnoreCase(replayed)) {
                replayedPass++;
            }
            if (report.consistent()) {
                vo.setConsistentCount(vo.getConsistentCount() + 1);
            } else {
                vo.setDiffCount(vo.getDiffCount() + 1);
                vo.getDiffSamples().add(sample);
            }
        }
        vo.setTotalCount(scoped.size());
        vo.setOriginalPassRate(rate(originalPass, scoped.size()));
        vo.setReplayedPassRate(rate(replayedPass, scoped.size()));
        vo.setPostloanMatureCount(mature);
        vo.setPostloanBadCount(bad);
        vo.setPostloanBadRate(rate(bad, mature));
        return vo;
    }

    private BatchReplayDiffSampleVo diffSample(DecisionReplayReportVo report, PostloanState postloan) {
        BatchReplayDiffSampleVo vo = new BatchReplayDiffSampleVo();
        vo.setDecisionId(report.decisionId());
        vo.setReplayStatus(report.status());
        String originalResult = StringUtils.blankToDefault(report.originalFinalResult(),
            report.originalMachineResult());
        String replayedResult = StringUtils.blankToDefault(report.replayedResult(), "");
        vo.setOriginalResult(originalResult);
        vo.setReplayedResult(replayedResult);
        vo.setResultChanged(!originalResult.equalsIgnoreCase(replayedResult));
        RemoteRiskSuggestion original = report.originalSuggestion() == null ? new RemoteRiskSuggestion()
            : report.originalSuggestion();
        RemoteRiskSuggestion replayed = report.replayedSuggestion() == null ? new RemoteRiskSuggestion()
            : report.replayedSuggestion();
        vo.setOriginalAmount(original.getAmount());
        vo.setReplayedAmount(replayed.getAmount());
        vo.setAmountDiff(diff(original.getAmount(), replayed.getAmount()));
        vo.setOriginalTerm(original.getTerm());
        vo.setReplayedTerm(replayed.getTerm());
        vo.setTermDiff(integerDiff(original.getTerm(), replayed.getTerm()));
        vo.setOriginalRate(original.getRate());
        vo.setReplayedRate(replayed.getRate());
        vo.setRateDiff(diff(original.getRate(), replayed.getRate()));
        vo.setOriginalReasonCodes(new ArrayList<>(report.originalReasonCodes()));
        vo.setReplayedReasonCodes(new ArrayList<>(report.replayedReasonCodes()));
        vo.setReasonCodeChanged(!Objects.equals(vo.getOriginalReasonCodes(), vo.getReplayedReasonCodes()));
        vo.setDifferences(new ArrayList<>(report.differences()));
        vo.setPostloanMature(postloan.mature());
        vo.setPostloanBad(postloan.bad());
        vo.setPostloanStatus(postloan.status());
        return vo;
    }

    private Map<Long, PostloanState> postloanStates(List<RiskDecision> decisions, LocalDateTime asOf) {
        Map<Long, PostloanState> result = new HashMap<>();
        if (decisions.isEmpty()) {
            return result;
        }
        List<RiskSample> samples = sampleMapper.selectList(Wrappers.<RiskSample>lambdaQuery()
            .orderByAsc(RiskSample::getSampleId));
        List<RiskSampleLabel> labels = labelMapper.selectList(Wrappers.<RiskSampleLabel>lambdaQuery()
            .orderByAsc(RiskSampleLabel::getLabelVersion));
        Map<Long, List<RiskSampleLabel>> labelsBySample = new HashMap<>();
        if (labels != null) {
            for (RiskSampleLabel label : labels) {
                if (label != null && label.getSampleId() != null) {
                    labelsBySample.computeIfAbsent(label.getSampleId(), ignored -> new ArrayList<>()).add(label);
                }
            }
        }
        Map<Long, List<RiskSample>> samplesByDecision = new HashMap<>();
        if (samples != null) {
            for (RiskSample sample : samples) {
                if (sample != null && sample.getDecisionId() != null) {
                    samplesByDecision.computeIfAbsent(sample.getDecisionId(), ignored -> new ArrayList<>()).add(sample);
                }
            }
        }
        for (RiskDecision decision : decisions) {
            boolean mature = false;
            boolean bad = false;
            for (RiskSample sample : samplesByDecision.getOrDefault(decision.getDecisionId(), List.of())) {
                for (RiskSampleLabel label : labelsBySample.getOrDefault(sample.getSampleId(), List.of())) {
                    if (!isMature(label, sample, asOf)) {
                        continue;
                    }
                    mature = true;
                    if (isBad(label)) {
                        bad = true;
                    }
                }
            }
            String status = !mature ? "IMMATURE" : bad ? "BAD" : "GOOD";
            result.put(decision.getDecisionId(), new PostloanState(mature, mature ? bad : null, status));
        }
        return result;
    }

    private boolean isMature(RiskSampleLabel label, RiskSample sample, LocalDateTime asOf) {
        if (label == null) {
            return false;
        }
        if ("MATURE".equalsIgnoreCase(StringUtils.blankToDefault(label.getLabelStatus(), ""))) {
            return true;
        }
        return sample != null && sample.getPerformanceStartTime() != null
            && !asOf.isBefore(sample.getPerformanceStartTime().plusDays(30));
    }

    private boolean isBad(RiskSampleLabel label) {
        if (label.getNumericValue() != null && label.getNumericValue().compareTo(BigDecimal.ZERO) > 0) {
            return true;
        }
        String value = StringUtils.blankToDefault(label.getLabelValue(), "").trim().toUpperCase(Locale.ROOT);
        return "BAD".equals(value) || "1".equals(value) || "Y".equals(value)
            || "BAD".equalsIgnoreCase(StringUtils.blankToDefault(label.getLabelType(), ""));
    }

    private BigDecimal diff(BigDecimal original, BigDecimal replayed) {
        if (original == null || replayed == null) {
            return original == null && replayed == null ? null : original == null ? replayed
                : replayed == null ? original.negate() : null;
        }
        return replayed.subtract(original).setScale(6, RoundingMode.HALF_UP);
    }

    private Integer integerDiff(Integer original, Integer replayed) {
        if (original == null || replayed == null) {
            return original == null && replayed == null ? null : original == null ? replayed : -original;
        }
        return replayed - original;
    }

    private BigDecimal rate(long numerator, long denominator) {
        if (denominator <= 0) {
            return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(numerator).divide(BigDecimal.valueOf(denominator), 4, RoundingMode.HALF_UP);
    }

    private record PostloanState(boolean mature, Boolean bad, String status) {
    }
}

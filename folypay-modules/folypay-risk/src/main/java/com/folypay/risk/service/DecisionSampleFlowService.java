package com.folypay.risk.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskSample;
import com.folypay.risk.domain.RiskYDef;
import com.folypay.risk.enums.FinalFlag;
import com.folypay.risk.enums.ProcessStatus;
import com.folypay.risk.enums.RiskResult;
import com.folypay.risk.mapper.RiskSampleMapper;
import com.folypay.risk.mapper.RiskYDefMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 决策样本自动回流：覆盖通过、拒绝、人工与补件决策，按 (decisionId, sampleType) 幂等，
 * 关联决策时点版本与变量快照引用；拒绝样本保持无表现标记且不得伪造借据。
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class DecisionSampleFlowService {

    private final RiskSampleMapper sampleMapper;
    private final RiskYDefMapper yDefMapper;
    private final IRiskSampleLabelService sampleLabelService;

    @Transactional(rollbackFor = Exception.class)
    public RiskSample generateFromDecision(RiskDecision decision) {
        if (decision == null || decision.getDecisionId() == null) {
            throw new ServiceException("自动样本回流缺少决策记录");
        }
        boolean effective = FinalFlag.Y.getCode().equals(decision.getFinalFlag())
            || ProcessStatus.SUCCESS.getCode().equals(decision.getProcessStatus());
        if (!effective) {
            return null;
        }
        String sampleType = sampleType(decision.getRiskResult());
        RiskSample existing = sampleMapper.selectByDecisionIdAndType(decision.getDecisionId(), sampleType);
        if (existing != null) {
            return existing;
        }
        if (decision.getCustomerId() == null) {
            throw new ServiceException("自动样本回流缺少客户ID: " + decision.getDecisionId());
        }
        RiskYDef yDef = yDefMapper.selectLatestPublished();
        if (yDef == null) {
            log.warn("未找到已发布Y定义，跳过自动样本回流: decisionId={}", decision.getDecisionId());
            return null;
        }
        LocalDateTime observationTime = decision.getDecisionTime() != null ? decision.getDecisionTime()
            : decision.getEndTime() != null ? decision.getEndTime() : LocalDateTime.now();
        int observationDays = yDef.getObservationDays() == null ? 0 : yDef.getObservationDays();
        int performanceDays = yDef.getPerformanceDays() == null ? 0 : yDef.getPerformanceDays();
        boolean rejected = RiskResult.REJECT.getCode().equals(decision.getRiskResult());
        LocalDateTime now = LocalDateTime.now();
        RiskSample sample = new RiskSample();
        sample.setSampleId(IdWorker.getId());
        sample.setSampleNo(truncate("DS-" + decision.getDecisionId() + "-" + sampleType, 64));
        sample.setDecisionId(decision.getDecisionId());
        sample.setCustomerId(decision.getCustomerId());
        sample.setBizType(decision.getBizType());
        sample.setBizId(decision.getBizId());
        sample.setSampleType(sampleType);
        sample.setObservationTime(observationTime);
        sample.setObservationStartTime(observationTime.minusDays(observationDays));
        sample.setObservationEndTime(observationTime);
        sample.setPerformanceStartTime(observationTime);
        sample.setPerformanceEndTime(observationTime.plusDays(performanceDays));
        sample.setVariableSetId(decision.getVariableSetId());
        sample.setVariableSetVersion(decision.getVariableSetVersion());
        sample.setOfflineDataVersion(decision.getOfflineDataVersion());
        sample.setSnapshotUri(decision.getSnapshotUri());
        sample.setSnapshotHash(decision.getSnapshotHash());
        sample.setPointInTimeStatus("NOT_CHECKED");
        sample.setSampleStatus("ACTIVE");
        sample.setRejectFlag(rejected ? "Y" : "N");
        sample.setRejectInferenceMethod("");
        sample.setSampleWeight(BigDecimal.ONE);
        sample.setChannel(decision.getChannel());
        sample.setCustomerGroup(decision.getCustomerGroup());
        sample.setRemark(truncate(decisionRemark(decision), 500));
        sample.setDelFlag("0");
        sample.setCreateTime(now);
        sample.setUpdateTime(now);
        try {
            if (sampleMapper.insert(sample) <= 0) {
                throw new ServiceException("决策样本自动回流保存失败: " + decision.getDecisionId());
            }
        } catch (DuplicateKeyException exception) {
            RiskSample concurrent = sampleMapper.selectByDecisionIdAndType(decision.getDecisionId(), sampleType);
            if (concurrent != null) {
                return concurrent;
            }
            throw new ServiceException("决策样本幂等键冲突: " + decision.getDecisionId(), exception);
        }
        sampleLabelService.initialize(sample, yDef);
        return sample;
    }

    private String sampleType(String riskResult) {
        if (RiskResult.PASS.getCode().equals(riskResult)) {
            return "DECISION_PASS";
        }
        if (RiskResult.REJECT.getCode().equals(riskResult)) {
            return "DECISION_REJECT";
        }
        if (RiskResult.MANUAL.getCode().equals(riskResult)) {
            return "DECISION_MANUAL";
        }
        if (RiskResult.SUPPLEMENT.getCode().equals(riskResult)) {
            return "DECISION_SUPPLEMENT";
        }
        return "DECISION_UNKNOWN";
    }

    private String decisionRemark(RiskDecision decision) {
        return "scene=" + StringUtils.blankToDefault(decision.getSceneCode(), "")
            + ";strategyVersion=" + StringUtils.blankToDefault(decision.getStrategyVersion(), "")
            + ";engineVersion=" + StringUtils.blankToDefault(decision.getEngineVersion(), "")
            + ";result=" + StringUtils.blankToDefault(decision.getRiskResult(), "")
            + ";final=" + StringUtils.blankToDefault(decision.getFinalFlag(), "N");
    }

    private String truncate(String value, int maximum) {
        return value == null || value.length() <= maximum ? value : value.substring(0, maximum);
    }
}

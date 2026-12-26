package com.folypay.risk.service;

import cn.hutool.core.util.IdUtil;
import cn.hutool.crypto.digest.DigestUtil;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskSample;
import com.folypay.risk.domain.RiskSampleLabel;
import com.folypay.risk.domain.RiskYDef;
import com.folypay.risk.domain.bo.RejectReleaseBo;
import com.folypay.risk.enums.RiskResult;
import com.folypay.risk.mapper.RiskDecisionMapper;
import com.folypay.risk.mapper.RiskSampleLabelMapper;
import com.folypay.risk.mapper.RiskSampleMapper;
import com.folypay.risk.mapper.RiskYDefMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 拒绝申请抽样放行与低额挑战反例获取：必须携带批准信息，按批准抽样比例或白名单确定性放行，
 * 记录放行原因与抽样概率；放行样本作为真实可观测样本，后续由真实还款事件成熟标签，
 * 不把未放行拒绝样本当作好/坏样本。
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class RejectSamplingReleaseService {

    private static final String SAMPLE_TYPE = "SAMPLING_RELEASE";
    private static final String CHALLENGE_SAMPLE_TYPE = "CHALLENGE_RELEASE";

    private final RiskDecisionMapper decisionMapper;
    private final RiskSampleMapper sampleMapper;
    private final RiskSampleLabelMapper labelMapper;
    private final RiskYDefMapper yDefMapper;
    private final JsonMapper jsonMapper;

    @Transactional(rollbackFor = Exception.class)
    public RejectReleaseResult release(RejectReleaseBo bo) {
        if (bo == null || bo.getDecisionId() == null) {
            throw new ServiceException("抽样放行缺少被拒绝决策ID");
        }
        if (bo.getApprovedBy() == null || StringUtils.isBlank(bo.getApprovalNo())) {
            throw new ServiceException("抽样放行必须记录审批流水与审批人");
        }
        if (StringUtils.isBlank(bo.getReleaseReason())) {
            throw new ServiceException("抽样放行原因不能为空");
        }
        RiskDecision decision = decisionMapper.selectById(bo.getDecisionId());
        if (decision == null) {
            throw new ServiceException("抽样放行决策不存在: " + bo.getDecisionId());
        }
        if (!RiskResult.REJECT.getCode().equals(decision.getRiskResult())) {
            throw new ServiceException("仅风险拒绝决策可进入抽样放行或低额挑战流程");
        }
        if (decision.getCustomerId() == null) {
            throw new ServiceException("抽样放行决策缺少客户ID");
        }
        boolean challenge = Boolean.TRUE.equals(bo.getLowAmountChallenge());
        String sampleType = challenge ? CHALLENGE_SAMPLE_TYPE : SAMPLE_TYPE;
        RiskSample existing = sampleMapper.selectByDecisionIdAndType(decision.getDecisionId(), sampleType);
        if (existing != null) {
            return new RejectReleaseResult(true, "DUPLICATE_RELEASE", existing.getSampleWeight(), 0, existing);
        }
        boolean whitelisted = inWhitelist(bo, decision);
        BigDecimal samplingRate = bo.getSamplingRate();
        if (!whitelisted && (samplingRate == null
            || samplingRate.compareTo(BigDecimal.ZERO) <= 0 || samplingRate.compareTo(BigDecimal.ONE) > 0)) {
            throw new ServiceException("抽样放行比例必须大于0且不超过1");
        }
        BigDecimal probability = whitelisted ? BigDecimal.ONE : samplingRate;
        int bucket = bucket(decision.getDecisionId(), decision.getCustomerId());
        boolean hit = whitelisted || BigDecimal.valueOf(bucket).divide(BigDecimal.valueOf(10000), 6,
            RoundingMode.HALF_UP).compareTo(probability) < 0;
        if (!hit) {
            return new RejectReleaseResult(false, "SAMPLING_BUCKET_MISS", probability, bucket, null);
        }
        RiskYDef yDef = yDefMapper.selectLatestPublished();
        if (yDef == null) {
            throw new ServiceException("抽样放行缺少已发布Y定义");
        }
        LocalDateTime now = LocalDateTime.now();
        int observationDays = yDef.getObservationDays() == null ? 0 : yDef.getObservationDays();
        int performanceDays = yDef.getPerformanceDays() == null ? 0 : yDef.getPerformanceDays();
        RiskSample sample = new RiskSample();
        sample.setSampleId(IdUtil.getSnowflakeNextId());
        sample.setSampleNo(truncate("RR-" + decision.getDecisionId() + "-" + sampleType, 64));
        sample.setDecisionId(decision.getDecisionId());
        sample.setCustomerId(decision.getCustomerId());
        sample.setBizType(decision.getBizType());
        sample.setBizId(decision.getBizId());
        sample.setSampleType(sampleType);
        sample.setObservationTime(now);
        sample.setObservationStartTime(now.minusDays(observationDays));
        sample.setObservationEndTime(now);
        sample.setPerformanceStartTime(now);
        sample.setPerformanceEndTime(now.plusDays(performanceDays));
        sample.setVariableSetId(decision.getVariableSetId());
        sample.setVariableSetVersion(decision.getVariableSetVersion());
        sample.setOfflineDataVersion(decision.getOfflineDataVersion());
        sample.setSnapshotUri(decision.getSnapshotUri());
        sample.setSnapshotHash(decision.getSnapshotHash());
        sample.setPointInTimeStatus("NOT_CHECKED");
        sample.setSampleStatus("ACTIVE");
        sample.setRejectFlag("N");
        sample.setRejectInferenceMethod("");
        sample.setSampleWeight(BigDecimal.ONE.divide(probability, 6, RoundingMode.HALF_UP));
        sample.setChannel(decision.getChannel());
        sample.setCustomerGroup(decision.getCustomerGroup());
        sample.setRemark(truncate(releaseRemark(bo, decision, probability, bucket, whitelisted, challenge), 500));
        sample.setDelFlag("0");
        sample.setCreateTime(now);
        sample.setUpdateTime(now);
        try {
            if (sampleMapper.insert(sample) <= 0) {
                throw new ServiceException("抽样放行样本保存失败: " + decision.getDecisionId());
            }
        } catch (DuplicateKeyException exception) {
            RiskSample concurrent = sampleMapper.selectByDecisionIdAndType(decision.getDecisionId(), sampleType);
            if (concurrent != null) {
                return new RejectReleaseResult(true, "DUPLICATE_RELEASE", concurrent.getSampleWeight(), bucket,
                    concurrent);
            }
            throw new ServiceException("抽样放行样本幂等键冲突: " + decision.getDecisionId(), exception);
        }
        RiskSampleLabel label = initialLabel(sample, yDef, now);
        if (labelMapper.insert(label) <= 0) {
            throw new ServiceException("抽样放行样本初始标签保存失败: " + decision.getDecisionId());
        }
        return new RejectReleaseResult(true, challenge ? "LOW_AMOUNT_CHALLENGE" : "SAMPLING_RELEASE",
            probability, bucket, sample);
    }

    private boolean inWhitelist(RejectReleaseBo bo, RiskDecision decision) {
        List<Long> decisions = bo.getWhitelistDecisionIds();
        if (decisions != null && decisions.contains(decision.getDecisionId())) {
            return true;
        }
        List<Long> customers = bo.getWhitelistCustomerIds();
        return customers != null && customers.contains(decision.getCustomerId());
    }

    private int bucket(Long decisionId, Long customerId) {
        String hash = DigestUtil.sha256Hex(decisionId + "|" + customerId + "|REJECT_RELEASE");
        return (int) Math.floorMod(Long.parseLong(hash.substring(0, 8), 16), 10000L);
    }

    private RiskSampleLabel initialLabel(RiskSample sample, RiskYDef yDef, LocalDateTime now) {
        RiskSampleLabel label = new RiskSampleLabel();
        label.setSampleId(sample.getSampleId());
        label.setYDefId(yDef.getYDefId());
        label.setYCode(yDef.getYCode());
        label.setYVersion(yDef.getVersionNo());
        label.setLabelVersion(1);
        label.setLabelType("INDETERMINATE");
        label.setLabelValue("");
        label.setLabelStatus("IMMATURE");
        label.setObservationTime(sample.getObservationTime());
        label.setPerformanceStartTime(sample.getPerformanceStartTime());
        label.setPerformanceEndTime(sample.getPerformanceEndTime());
        label.setRejectInferenceFlag("N");
        label.setInvalidateReason("");
        label.setSourceEventId("");
        label.setDelFlag("0");
        label.setCreateTime(now);
        label.setUpdateTime(now);
        return label;
    }

    private String releaseRemark(RejectReleaseBo bo, RiskDecision decision, BigDecimal probability, int bucket,
                                 boolean whitelisted, boolean challenge) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("approvalNo", bo.getApprovalNo());
        value.put("approvedBy", bo.getApprovedBy());
        value.put("releaseReason", bo.getReleaseReason());
        value.put("samplingProbability", probability);
        value.put("bucket", bucket);
        value.put("whitelisted", whitelisted);
        value.put("lowAmountChallenge", challenge);
        value.put("lowAmountLimit", bo.getLowAmountLimit());
        value.put("originalRiskResult", decision.getRiskResult());
        return "rejectRelease=" + jsonMapper.writeValueAsString(value);
    }

    private String truncate(String value, int maximum) {
        return value == null || value.length() <= maximum ? value : value.substring(0, maximum);
    }
}

package com.folypay.risk.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskSample;
import com.folypay.risk.domain.RiskSampleLabel;
import com.folypay.risk.domain.RiskYDef;
import com.folypay.risk.domain.bo.RiskSampleLabelBo;
import com.folypay.risk.domain.vo.RiskSampleLabelVo;
import com.folypay.risk.mapper.RiskSampleLabelMapper;
import com.folypay.risk.mapper.RiskSampleMapper;
import com.folypay.risk.mapper.RiskYDefMapper;
import com.folypay.risk.service.IRiskSampleLabelService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 风险样本版本化标签服务实现。 */
@Service
@RequiredArgsConstructor
public class RiskSampleLabelServiceImpl extends ServiceImpl<RiskSampleLabelMapper, RiskSampleLabel>
    implements IRiskSampleLabelService {

    private static final Set<String> REAL_LABEL_TYPES = Set.of("GOOD", "BAD", "INDETERMINATE", "FRAUD");
    private final RiskSampleLabelMapper sampleLabelMapper;
    private final RiskSampleMapper sampleMapper;
    private final RiskYDefMapper yDefMapper;

    @Override
    public RiskSampleLabelVo queryById(Long labelId) {
        return sampleLabelMapper.selectVoById(labelId);
    }

    @Override
    public PageResult<RiskSampleLabelVo> queryPageList(RiskSampleLabelBo bo, PageQuery pageQuery) {
        Page<RiskSampleLabelVo> result = sampleLabelMapper.selectVoPage(pageQuery.build(), buildQueryWrapper(bo));
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    @Override
    public List<RiskSampleLabelVo> queryList(RiskSampleLabelBo bo) {
        return sampleLabelMapper.selectVoList(buildQueryWrapper(bo));
    }

    @Override
    public List<RiskSampleLabelVo> queryBySampleId(Long sampleId) {
        return MapstructUtils.convert(labels(sampleId), RiskSampleLabelVo.class);
    }

    private LambdaQueryWrapper<RiskSampleLabel> buildQueryWrapper(RiskSampleLabelBo bo) {
        return QueryBuilder.lambda(RiskSampleLabel.class)
            .eqIfPresent(RiskSampleLabel::getSampleId, bo.getSampleId())
            .eqIfPresent(RiskSampleLabel::getYDefId, bo.getYDefId())
            .eqIfText(RiskSampleLabel::getLabelStatus, bo.getLabelStatus())
            .eqIfText(RiskSampleLabel::getYCode, bo.getYCode())
            .orderByAsc(RiskSampleLabel::getSampleId, RiskSampleLabel::getYDefId, RiskSampleLabel::getLabelVersion).build();
    }

    @Override
    public RiskSampleLabelVo initialize(RiskSample sample, RiskYDef yDef) {
        if (sample == null || sample.getSampleId() == null || yDef == null) {
            throw new ServiceException("样本及Y定义完整后才能初始化标签");
        }
        RiskSampleLabel label = baseLabel(sample, yDef, 1);
        boolean rejected = "Y".equals(sample.getRejectFlag());
        label.setLabelType(rejected ? "NOT_APPLICABLE" : "INDETERMINATE");
        label.setLabelStatus(rejected ? "NOT_APPLICABLE" : "IMMATURE");
        label.setRejectInferenceFlag("N");
        if (sampleLabelMapper.insert(label) <= 0) {
            throw new ServiceException("样本初始标签保存失败");
        }
        return MapstructUtils.convert(label, RiskSampleLabelVo.class);
    }

    @Override
    public RiskSampleLabelVo append(RiskSampleLabelBo bo) {
        RiskSample sample = requireSample(bo.getSampleId());
        if (!"ACTIVE".equals(sample.getSampleStatus())) {
            throw new ServiceException("失效或排除样本不能追加业务标签，请使用失效流程");
        }
        RiskYDef yDef = requireYDef(bo.getYDefId());
        if (!Set.of("PUBLISHED", "RETIRED").contains(yDef.getYStatus())) {
            throw new ServiceException("样本标签必须绑定已发布或历史已退役的Y定义");
        }
        boolean rejected = "Y".equals(sample.getRejectFlag());
        boolean fraud = "FRAUD".equals(bo.getLabelType());
        if (rejected && !fraud && (!"REJECT_INFERENCE".equals(bo.getLabelType())
            || StringUtils.isBlank(sample.getRejectInferenceMethod()))) {
            throw new ServiceException("拒绝样本不得擅自标记GOOD/BAD；拒绝推断必须登记独立口径和权重");
        }
        if (!rejected && !REAL_LABEL_TYPES.contains(bo.getLabelType())) {
            throw new ServiceException("真实表现样本标签只能为GOOD、BAD、FRAUD或INDETERMINATE");
        }
        int nextVersion = labels(sample.getSampleId()).stream()
            .filter(label -> label.getYDefId().equals(yDef.getYDefId()))
            .map(RiskSampleLabel::getLabelVersion).max(Integer::compareTo).orElse(0) + 1;
        RiskSampleLabel label = baseLabel(sample, yDef, nextVersion);
        label.setLabelType(bo.getLabelType());
        label.setLabelValue(bo.getLabelValue());
        label.setNumericValue(bo.getNumericValue());
        label.setLabelStatus(fraud ? "MATURE" : "IMMATURE");
        label.setSourceEventId(bo.getSourceEventId());
        label.setRejectInferenceFlag(rejected && !fraud ? "Y" : "N");
        label.setRemark(bo.getRemark());
        if (fraud) {
            label.setNumericValue(java.math.BigDecimal.ONE);
            label.setMatureTime(LocalDateTime.now());
            label.setMaturityCheckTime(LocalDateTime.now());
        }
        if (sampleLabelMapper.insert(label) <= 0) {
            throw new ServiceException("样本标签新版本保存失败");
        }
        bo.setLabelId(label.getLabelId());
        return MapstructUtils.convert(label, RiskSampleLabelVo.class);
    }

    private RiskSampleLabel baseLabel(RiskSample sample, RiskYDef yDef, int version) {
        RiskSampleLabel label = new RiskSampleLabel();
        label.setSampleId(sample.getSampleId());
        label.setYDefId(yDef.getYDefId());
        label.setYCode(yDef.getYCode());
        label.setYVersion(yDef.getVersionNo());
        label.setLabelVersion(version);
        label.setObservationTime(sample.getObservationTime());
        label.setPerformanceStartTime(sample.getPerformanceStartTime());
        label.setPerformanceEndTime(sample.getPerformanceEndTime());
        label.setLabelValue("");
        label.setInvalidateReason("");
        label.setSourceEventId("");
        return label;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int matureDue(LocalDateTime now) {
        if (now == null) {
            throw new ServiceException("标签成熟校验时间不能为空");
        }
        List<RiskSampleLabel> due = sampleLabelMapper.selectList(QueryBuilder.lambda(RiskSampleLabel.class)
            .eq(RiskSampleLabel::getLabelStatus, "IMMATURE")
            .le(RiskSampleLabel::getPerformanceEndTime, now)
            .orderByAsc(RiskSampleLabel::getLabelId).build());
        int matured = 0;
        for (RiskSampleLabel label : due) {
            RiskSample sample = sampleMapper.selectById(label.getSampleId());
            if (sample == null || !"ACTIVE".equals(sample.getSampleStatus())
                || !"PASSED".equals(sample.getPointInTimeStatus())) {
                continue;
            }
            Long currentYDefId = label.getYDefId();
            boolean superseded = labels(sample.getSampleId()).stream()
                .anyMatch(candidate -> candidate.getYDefId().equals(currentYDefId)
                    && candidate.getLabelVersion() > label.getLabelVersion());
            if (superseded) {
                continue;
            }
            if ("Y".equals(sample.getRejectFlag()) && !"Y".equals(label.getRejectInferenceFlag())) {
                continue;
            }
            label.setLabelStatus("MATURE");
            label.setMatureTime(label.getPerformanceEndTime());
            label.setMaturityCheckTime(now);
            if (sampleLabelMapper.updateById(label) <= 0) {
                throw new ServiceException("样本标签成熟状态保存失败: " + label.getLabelId());
            }
            matured++;
        }
        return matured;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int invalidateForSample(Long sampleId, String reason) {
        if (StringUtils.isBlank(reason)) {
            throw new ServiceException("标签失效原因不能为空");
        }
        Map<Long, RiskSampleLabel> latest = new LinkedHashMap<>();
        labels(sampleId).forEach(label -> latest.merge(label.getYDefId(), label,
            (left, right) -> left.getLabelVersion() >= right.getLabelVersion() ? left : right));
        int invalidated = 0;
        for (RiskSampleLabel current : latest.values()) {
            if ("INVALID".equals(current.getLabelStatus()) || "NOT_APPLICABLE".equals(current.getLabelStatus())) {
                continue;
            }
            RiskSampleLabel invalid = copyForInvalidation(current, reason);
            if (sampleLabelMapper.insert(invalid) <= 0) {
                throw new ServiceException("失效标签版本保存失败: " + current.getLabelId());
            }
            invalidated++;
        }
        return invalidated;
    }

    private RiskSampleLabel copyForInvalidation(RiskSampleLabel current, String reason) {
        RiskSampleLabel invalid = new RiskSampleLabel();
        invalid.setSampleId(current.getSampleId());
        invalid.setYDefId(current.getYDefId());
        invalid.setYCode(current.getYCode());
        invalid.setYVersion(current.getYVersion());
        invalid.setLabelVersion(current.getLabelVersion() + 1);
        invalid.setLabelType(current.getLabelType());
        invalid.setLabelValue(current.getLabelValue());
        invalid.setNumericValue(current.getNumericValue());
        invalid.setLabelStatus("INVALID");
        invalid.setObservationTime(current.getObservationTime());
        invalid.setPerformanceStartTime(current.getPerformanceStartTime());
        invalid.setPerformanceEndTime(current.getPerformanceEndTime());
        invalid.setMaturityCheckTime(LocalDateTime.now());
        invalid.setInvalidateReason(reason);
        invalid.setSourceEventId(current.getSourceEventId());
        invalid.setRejectInferenceFlag(current.getRejectInferenceFlag());
        invalid.setRemark(current.getRemark());
        return invalid;
    }

    private List<RiskSampleLabel> labels(Long sampleId) {
        return sampleLabelMapper.selectList(QueryBuilder.lambda(RiskSampleLabel.class)
            .eq(RiskSampleLabel::getSampleId, sampleId)
            .orderByAsc(RiskSampleLabel::getYDefId, RiskSampleLabel::getLabelVersion).build());
    }

    private RiskSample requireSample(Long sampleId) {
        RiskSample sample = sampleId == null ? null : sampleMapper.selectById(sampleId);
        if (sample == null) {
            throw new ServiceException("样本不存在: " + sampleId);
        }
        return sample;
    }

    private RiskYDef requireYDef(Long yDefId) {
        RiskYDef yDef = yDefId == null ? null : yDefMapper.selectById(yDefId);
        if (yDef == null) {
            throw new ServiceException("Y定义不存在: " + yDefId);
        }
        return yDef;
    }

    @Override
    public Boolean updateByBo(RiskSampleLabelBo bo) {
        throw new ServiceException("标签修正只能追加新版本，不允许覆盖历史标签");
    }

    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        throw new ServiceException("样本标签历史不允许删除");
    }
}

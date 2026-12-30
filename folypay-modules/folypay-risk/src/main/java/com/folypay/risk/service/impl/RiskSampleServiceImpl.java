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
import com.folypay.risk.domain.RiskYDef;
import com.folypay.risk.domain.bo.RiskSampleBo;
import com.folypay.risk.domain.vo.RiskSampleVo;
import com.folypay.risk.mapper.RiskSampleMapper;
import com.folypay.risk.mapper.RiskYDefMapper;
import com.folypay.risk.service.IRiskSampleLabelService;
import com.folypay.risk.service.IRiskSampleService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

/** 风险样本观察期、表现期和失效服务实现。 */
@Service
@RequiredArgsConstructor
public class RiskSampleServiceImpl extends ServiceImpl<RiskSampleMapper, RiskSample> implements IRiskSampleService {

    private final RiskSampleMapper sampleMapper;
    private final RiskYDefMapper yDefMapper;
    private final IRiskSampleLabelService sampleLabelService;

    @Override
    public RiskSampleVo queryById(Long sampleId) {
        RiskSampleVo sample = sampleMapper.selectVoById(sampleId);
        if (sample != null) {
            sample.setLabels(sampleLabelService.queryBySampleId(sampleId));
        }
        return sample;
    }

    @Override
    public PageResult<RiskSampleVo> queryPageList(RiskSampleBo bo, PageQuery pageQuery) {
        Page<RiskSampleVo> result = sampleMapper.selectVoPage(pageQuery.build(), buildQueryWrapper(bo));
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    @Override
    public List<RiskSampleVo> queryList(RiskSampleBo bo) {
        return sampleMapper.selectVoList(buildQueryWrapper(bo));
    }

    private LambdaQueryWrapper<RiskSample> buildQueryWrapper(RiskSampleBo bo) {
        return QueryBuilder.lambda(RiskSample.class)
            .eqIfText(RiskSample::getSampleNo, bo.getSampleNo())
            .eqIfPresent(RiskSample::getDecisionId, bo.getDecisionId())
            .eqIfPresent(RiskSample::getCustomerId, bo.getCustomerId())
            .eqIfText(RiskSample::getSampleType, bo.getSampleType())
            .eqIfText(RiskSample::getSampleStatus, bo.getSampleStatus())
            .eqIfText(RiskSample::getPointInTimeStatus, bo.getPointInTimeStatus())
            .eqIfText(RiskSample::getRejectFlag, bo.getRejectFlag())
            .orderByDesc(RiskSample::getSampleId).build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskSampleVo register(RiskSampleBo bo) {
        if (bo == null || bo.getYDefId() == null || bo.getCustomerId() == null
            || bo.getObservationTime() == null || StringUtils.isBlank(bo.getSampleNo())) {
            throw new ServiceException("样本编号、客户、观察点和Y定义不能为空");
        }
        RiskYDef yDef = yDefMapper.selectById(bo.getYDefId());
        if (yDef == null || !"PUBLISHED".equals(yDef.getYStatus())) {
            throw new ServiceException("样本必须绑定已发布的Y定义版本");
        }
        RiskSample sample = MapstructUtils.convert(bo, RiskSample.class);
        sample.setSampleId(null);
        sample.setSampleType(StringUtils.isBlank(sample.getSampleType()) ? "ORIGINAL" : sample.getSampleType());
        sample.setObservationStartTime(sample.getObservationTime().minusDays(yDef.getObservationDays()));
        sample.setObservationEndTime(sample.getObservationTime());
        sample.setPerformanceStartTime(sample.getObservationTime());
        sample.setPerformanceEndTime(sample.getObservationTime().plusDays(yDef.getPerformanceDays()));
        sample.setPointInTimeStatus(StringUtils.isBlank(sample.getPointInTimeStatus()) ? "NOT_CHECKED" : sample.getPointInTimeStatus());
        sample.setSampleStatus("ACTIVE");
        sample.setRejectFlag(StringUtils.isBlank(sample.getRejectFlag()) ? "N" : sample.getRejectFlag());
        sample.setSampleWeight(sample.getSampleWeight() == null ? BigDecimal.ONE : sample.getSampleWeight());
        if (!"Y".equals(sample.getRejectFlag()) && !"N".equals(sample.getRejectFlag())) {
            throw new ServiceException("样本拒绝标志只能为Y或N");
        }
        if ("Y".equals(sample.getRejectFlag())) {
            if (sample.getLoanContractId() != null) {
                throw new ServiceException("被拒绝申请不应存在可观测借据，不能作为真实贷后表现样本");
            }
            if (StringUtils.isNotBlank(sample.getRejectInferenceMethod())) {
                sample.setSampleType("REJECT_INFERENCE");
            }
        } else if (StringUtils.isNotBlank(sample.getRejectInferenceMethod())) {
            throw new ServiceException("非拒绝样本不能配置拒绝推断口径");
        }
        if (sample.getSampleWeight().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("样本权重必须大于0");
        }
        try {
            if (sampleMapper.insert(sample) <= 0) {
                throw new ServiceException("样本保存失败");
            }
        } catch (DuplicateKeyException exception) {
            throw new ServiceException("样本编号已存在: " + sample.getSampleNo(), exception);
        }
        bo.setSampleId(sample.getSampleId());
        sampleLabelService.initialize(sample, yDef);
        return queryById(sample.getSampleId());
    }

    @Override
    public Boolean updateByBo(RiskSampleBo bo) {
        RiskSample existing = requireSample(bo.getSampleId());
        existing.setRemark(bo.getRemark());
        return sampleMapper.updateById(existing) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskSampleVo invalidate(Long sampleId, String reason) {
        if (StringUtils.isBlank(reason)) {
            throw new ServiceException("样本失效原因不能为空");
        }
        RiskSample sample = requireSample(sampleId);
        if (!"ACTIVE".equals(sample.getSampleStatus())) {
            throw new ServiceException("仅有效样本可以执行失效操作");
        }
        sample.setSampleStatus("INVALID");
        sampleLabelService.invalidateForSample(sampleId, reason);
        if (sampleMapper.updateById(sample) <= 0) {
            throw new ServiceException("样本失效状态保存失败");
        }
        return queryById(sampleId);
    }

    private RiskSample requireSample(Long sampleId) {
        RiskSample sample = sampleId == null ? null : sampleMapper.selectById(sampleId);
        if (sample == null) {
            throw new ServiceException("样本不存在: " + sampleId);
        }
        return sample;
    }

    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        throw new ServiceException("样本及其标签历史不允许删除");
    }
}

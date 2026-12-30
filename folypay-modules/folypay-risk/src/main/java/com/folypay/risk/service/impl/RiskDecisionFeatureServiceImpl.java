package com.folypay.risk.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskDecisionFeature;
import com.folypay.risk.domain.bo.RiskDecisionFeatureBo;
import com.folypay.risk.domain.vo.RiskDecisionFeatureVo;
import com.folypay.risk.mapper.RiskDecisionFeatureMapper;
import com.folypay.risk.service.IRiskDecisionFeatureService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;

/**
 * 风险决策变量快照服务实现。
 */
@RequiredArgsConstructor
@Service
public class RiskDecisionFeatureServiceImpl extends ServiceImpl<RiskDecisionFeatureMapper, RiskDecisionFeature>
    implements IRiskDecisionFeatureService {

    private final RiskDecisionFeatureMapper featureMapper;

    @Override
    public RiskDecisionFeatureVo queryById(Long featureId) {
        return featureMapper.selectVoById(featureId);
    }

    @Override
    public PageResult<RiskDecisionFeatureVo> queryPageList(RiskDecisionFeatureBo bo, PageQuery pageQuery) {
        Page<RiskDecisionFeatureVo> result = featureMapper.selectVoPage(pageQuery.build(), buildQueryWrapper(bo));
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    @Override
    public List<RiskDecisionFeatureVo> queryList(RiskDecisionFeatureBo bo) {
        return featureMapper.selectVoList(buildQueryWrapper(bo));
    }

    private LambdaQueryWrapper<RiskDecisionFeature> buildQueryWrapper(RiskDecisionFeatureBo bo) {
        return QueryBuilder.lambda(RiskDecisionFeature.class)
            .eqIfPresent(RiskDecisionFeature::getDecisionId, bo.getDecisionId())
            .eqIfText(RiskDecisionFeature::getVariableCode, bo.getVariableCode())
            .eqIfText(RiskDecisionFeature::getSourceType, bo.getSourceType())
            .eqIfText(RiskDecisionFeature::getQualityStatus, bo.getQualityStatus())
            .eqIfText(RiskDecisionFeature::getMissingReason, bo.getMissingReason())
            .orderByDesc(RiskDecisionFeature::getFeatureId)
            .build();
    }

    @Override
    public Boolean insertByBo(RiskDecisionFeatureBo bo) {
        RiskDecisionFeature add = MapstructUtils.convert(bo, RiskDecisionFeature.class);
        validEntityBeforeSave(add);
        boolean saved = featureMapper.insert(add) > 0;
        if (saved) {
            bo.setFeatureId(add.getFeatureId());
        }
        return saved;
    }

    @Override
    public Boolean updateByBo(RiskDecisionFeatureBo bo) {
        throw new ServiceException("决策变量证据仅允许追加，不可修改");
    }

    private void validEntityBeforeSave(RiskDecisionFeature entity) {
        // 后续变量时点与缺失原因校验在此扩展。
    }

    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        throw new ServiceException("决策变量证据仅允许追加，不可删除");
    }
}

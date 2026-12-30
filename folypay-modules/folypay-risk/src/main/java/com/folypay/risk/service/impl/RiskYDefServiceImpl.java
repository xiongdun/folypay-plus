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
import com.folypay.risk.domain.RiskModelVersion;
import com.folypay.risk.domain.RiskSampleLabel;
import com.folypay.risk.domain.RiskYDef;
import com.folypay.risk.domain.bo.RiskYDefBo;
import com.folypay.risk.domain.vo.RiskYDefVo;
import com.folypay.risk.mapper.RiskModelVersionMapper;
import com.folypay.risk.mapper.RiskSampleLabelMapper;
import com.folypay.risk.mapper.RiskYDefMapper;
import com.folypay.risk.service.IRiskYDefService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.Objects;

/** 风险Y定义版本服务实现。 */
@Service
@RequiredArgsConstructor
public class RiskYDefServiceImpl extends ServiceImpl<RiskYDefMapper, RiskYDef> implements IRiskYDefService {

    private final RiskYDefMapper yDefMapper;
    private final RiskModelVersionMapper modelVersionMapper;
    private final RiskSampleLabelMapper sampleLabelMapper;

    @Override
    public RiskYDefVo queryById(Long yDefId) {
        return yDefMapper.selectVoById(yDefId);
    }

    @Override
    public PageResult<RiskYDefVo> queryPageList(RiskYDefBo bo, PageQuery pageQuery) {
        Page<RiskYDefVo> result = yDefMapper.selectVoPage(pageQuery.build(), buildQueryWrapper(bo));
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    @Override
    public List<RiskYDefVo> queryList(RiskYDefBo bo) {
        return yDefMapper.selectVoList(buildQueryWrapper(bo));
    }

    private LambdaQueryWrapper<RiskYDef> buildQueryWrapper(RiskYDefBo bo) {
        return QueryBuilder.lambda(RiskYDef.class)
            .eqIfText(RiskYDef::getYCode, bo.getYCode())
            .eqIfText(RiskYDef::getVersionNo, bo.getVersionNo())
            .eqIfText(RiskYDef::getYStatus, bo.getYStatus())
            .orderByDesc(RiskYDef::getYDefId).build();
    }

    @Override
    public RiskYDefVo insertByBo(RiskYDefBo bo) {
        RiskYDef yDef = MapstructUtils.convert(bo, RiskYDef.class);
        validate(yDef);
        yDef.setYDefId(null);
        yDef.setYStatus("DRAFT");
        try {
            if (yDefMapper.insert(yDef) <= 0) {
                throw new ServiceException("Y定义保存失败");
            }
        } catch (DuplicateKeyException exception) {
            throw new ServiceException("Y定义编码和版本已存在", exception);
        }
        bo.setYDefId(yDef.getYDefId());
        return MapstructUtils.convert(yDef, RiskYDefVo.class);
    }

    @Override
    public Boolean updateByBo(RiskYDefBo bo) {
        RiskYDef existing = requireYDef(bo.getYDefId());
        if (!"DRAFT".equals(existing.getYStatus())) {
            throw new ServiceException("已发布或退役Y定义不可修改，请创建新版本");
        }
        RiskYDef update = MapstructUtils.convert(bo, RiskYDef.class);
        validate(update);
        if (!Objects.equals(existing.getYCode(), update.getYCode())
            || !Objects.equals(existing.getVersionNo(), update.getVersionNo())) {
            throw new ServiceException("Y定义编码和版本不可修改");
        }
        update.setYStatus("DRAFT");
        return yDefMapper.updateById(update) > 0;
    }

    @Override
    public RiskYDefVo publish(Long yDefId) {
        RiskYDef yDef = requireYDef(yDefId);
        if ("PUBLISHED".equals(yDef.getYStatus())) {
            return MapstructUtils.convert(yDef, RiskYDefVo.class);
        }
        if (!"DRAFT".equals(yDef.getYStatus())) {
            throw new ServiceException("仅草稿Y定义可以发布");
        }
        if (StringUtils.isBlank(yDef.getGoodDefinition()) || StringUtils.isBlank(yDef.getBadDefinition())
            || StringUtils.isBlank(yDef.getMaturityRule())) {
            throw new ServiceException("好客户、坏客户及成熟失效规则完整后才能发布Y定义");
        }
        yDef.setYStatus("PUBLISHED");
        if (yDefMapper.updateById(yDef) <= 0) {
            throw new ServiceException("Y定义发布失败");
        }
        return MapstructUtils.convert(yDef, RiskYDefVo.class);
    }

    private void validate(RiskYDef yDef) {
        if (yDef == null || yDef.getObservationDays() == null || yDef.getObservationDays() < 0
            || yDef.getPerformanceDays() == null || yDef.getPerformanceDays() <= 0) {
            throw new ServiceException("Y定义观察期必须大于等于0且表现期必须大于0");
        }
    }

    private RiskYDef requireYDef(Long yDefId) {
        RiskYDef yDef = yDefId == null ? null : yDefMapper.selectById(yDefId);
        if (yDef == null) {
            throw new ServiceException("Y定义不存在: " + yDefId);
        }
        return yDef;
    }

    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        if (ids == null || ids.isEmpty()) {
            return false;
        }
        for (Long yDefId : ids) {
            RiskYDef yDef = requireYDef(yDefId);
            Long versions = modelVersionMapper.selectCount(QueryBuilder.lambda(RiskModelVersion.class)
                .eq(RiskModelVersion::getYDefId, yDefId).build());
            Long labels = sampleLabelMapper.selectCount(QueryBuilder.lambda(RiskSampleLabel.class)
                .eq(RiskSampleLabel::getYDefId, yDefId).build());
            if (!"DRAFT".equals(yDef.getYStatus()) || versions > 0 || labels > 0) {
                throw new ServiceException("已发布或被引用的Y定义不允许删除: " + yDefId);
            }
        }
        return yDefMapper.deleteByIds(ids) > 0;
    }
}

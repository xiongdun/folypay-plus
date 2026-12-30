package com.folypay.risk.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskDecisionRuleHit;
import com.folypay.risk.domain.bo.RiskDecisionRuleHitBo;
import com.folypay.risk.domain.vo.RiskDecisionRuleHitVo;
import com.folypay.risk.mapper.RiskDecisionRuleHitMapper;
import com.folypay.risk.service.IRiskDecisionRuleHitService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;

/**
 * 风险规则命中证据服务实现。
 */
@RequiredArgsConstructor
@Service
public class RiskDecisionRuleHitServiceImpl extends ServiceImpl<RiskDecisionRuleHitMapper, RiskDecisionRuleHit>
    implements IRiskDecisionRuleHitService {

    private final RiskDecisionRuleHitMapper ruleHitMapper;

    @Override
    public RiskDecisionRuleHitVo queryById(Long ruleHitId) {
        return ruleHitMapper.selectVoById(ruleHitId);
    }

    @Override
    public PageResult<RiskDecisionRuleHitVo> queryPageList(RiskDecisionRuleHitBo bo, PageQuery pageQuery) {
        Page<RiskDecisionRuleHitVo> result = ruleHitMapper.selectVoPage(pageQuery.build(), buildQueryWrapper(bo));
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    @Override
    public List<RiskDecisionRuleHitVo> queryList(RiskDecisionRuleHitBo bo) {
        return ruleHitMapper.selectVoList(buildQueryWrapper(bo));
    }

    private LambdaQueryWrapper<RiskDecisionRuleHit> buildQueryWrapper(RiskDecisionRuleHitBo bo) {
        return QueryBuilder.lambda(RiskDecisionRuleHit.class)
            .eqIfPresent(RiskDecisionRuleHit::getDecisionId, bo.getDecisionId())
            .eqIfPresent(RiskDecisionRuleHit::getNodeRecordId, bo.getNodeRecordId())
            .eqIfText(RiskDecisionRuleHit::getRuleCode, bo.getRuleCode())
            .eqIfText(RiskDecisionRuleHit::getHitResult, bo.getHitResult())
            .orderByDesc(RiskDecisionRuleHit::getRuleHitId)
            .build();
    }

    @Override
    public Boolean insertByBo(RiskDecisionRuleHitBo bo) {
        RiskDecisionRuleHit add = MapstructUtils.convert(bo, RiskDecisionRuleHit.class);
        validEntityBeforeSave(add);
        boolean saved = ruleHitMapper.insert(add) > 0;
        if (saved) {
            bo.setRuleHitId(add.getRuleHitId());
        }
        return saved;
    }

    @Override
    public Boolean updateByBo(RiskDecisionRuleHitBo bo) {
        throw new ServiceException("规则命中证据仅允许追加，不可修改");
    }

    private void validEntityBeforeSave(RiskDecisionRuleHit entity) {
        // 后续规则命中追加写约束在此扩展。
    }

    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        throw new ServiceException("规则命中证据仅允许追加，不可删除");
    }
}

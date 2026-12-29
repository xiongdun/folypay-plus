package com.folypay.risk.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskStrategy;
import com.folypay.risk.domain.RiskStrategyVersion;
import com.folypay.risk.domain.bo.RiskStrategyBo;
import com.folypay.risk.domain.vo.RiskStrategyVo;
import com.folypay.risk.mapper.RiskStrategyMapper;
import com.folypay.risk.mapper.RiskStrategyVersionMapper;
import com.folypay.risk.service.IRiskStrategyService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 风险策略主档服务实现。
 */
@Service
@RequiredArgsConstructor
public class RiskStrategyServiceImpl extends ServiceImpl<RiskStrategyMapper, RiskStrategy>
    implements IRiskStrategyService {

    private static final Set<String> STRATEGY_TYPES = Set.of("RULE_SET", "DECISION_TABLE", "DECISION_TREE", "DAG");

    private final RiskStrategyMapper strategyMapper;
    private final RiskStrategyVersionMapper strategyVersionMapper;

    @Override
    public RiskStrategyVo queryById(Long strategyId) {
        return strategyMapper.selectVoById(strategyId);
    }

    @Override
    public PageResult<RiskStrategyVo> queryPageList(RiskStrategyBo bo, PageQuery pageQuery) {
        Page<RiskStrategyVo> result = strategyMapper.selectVoPage(pageQuery.build(), buildQueryWrapper(bo));
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    @Override
    public List<RiskStrategyVo> queryList(RiskStrategyBo bo) {
        return strategyMapper.selectVoList(buildQueryWrapper(bo));
    }

    private LambdaQueryWrapper<RiskStrategy> buildQueryWrapper(RiskStrategyBo bo) {
        return QueryBuilder.lambda(RiskStrategy.class)
            .eqIfText(RiskStrategy::getStrategyCode, bo.getStrategyCode())
            .likeIfText(RiskStrategy::getStrategyName, bo.getStrategyName())
            .eqIfText(RiskStrategy::getSceneCode, bo.getSceneCode())
            .eqIfText(RiskStrategy::getStrategyType, bo.getStrategyType())
            .eqIfText(RiskStrategy::getStrategyStatus, bo.getStrategyStatus())
            .orderByDesc(RiskStrategy::getCreateTime)
            .orderByDesc(RiskStrategy::getStrategyId)
            .build();
    }

    @Override
    public Boolean insertByBo(RiskStrategyBo bo) {
        RiskStrategy add = MapstructUtils.convert(bo, RiskStrategy.class);
        validate(add);
        add.setStrategyId(IdWorker.getId());
        add.setCurrentVersion("");
        add.setCurrentReleaseId(null);
        add.setStrategyStatus("DRAFT");
        try {
            boolean saved = strategyMapper.insert(add) > 0;
            if (saved) {
                bo.setStrategyId(add.getStrategyId());
            }
            return saved;
        } catch (DuplicateKeyException exception) {
            throw new ServiceException("策略编码已存在: " + add.getStrategyCode(), exception);
        }
    }

    @Override
    public Boolean updateByBo(RiskStrategyBo bo) {
        RiskStrategy existing = requireStrategy(bo.getStrategyId());
        RiskStrategy update = MapstructUtils.convert(bo, RiskStrategy.class);
        validate(update);
        if (!Objects.equals(existing.getStrategyCode(), update.getStrategyCode())) {
            throw new ServiceException("策略编码不可修改");
        }
        boolean structureChanged = !Objects.equals(existing.getSceneCode(), update.getSceneCode())
            || !Objects.equals(existing.getStrategyType(), update.getStrategyType());
        if (structureChanged && !strategyVersionMapper.selectByStrategyId(existing.getStrategyId()).isEmpty()) {
            throw new ServiceException("已有版本的策略场景和类型不可修改");
        }
        existing.setStrategyName(update.getStrategyName());
        existing.setSceneCode(update.getSceneCode());
        existing.setStrategyType(update.getStrategyType());
        existing.setOwnerId(update.getOwnerId());
        existing.setDescription(update.getDescription());
        existing.setRemark(update.getRemark());
        return strategyMapper.updateById(existing) > 0;
    }

    private void validate(RiskStrategy strategy) {
        if (strategy == null || StringUtils.isBlank(strategy.getStrategyCode())
            || StringUtils.isBlank(strategy.getStrategyName()) || StringUtils.isBlank(strategy.getSceneCode())) {
            throw new ServiceException("策略编码、名称和场景不能为空");
        }
        if (!STRATEGY_TYPES.contains(strategy.getStrategyType())) {
            throw new ServiceException("不支持的策略类型: " + strategy.getStrategyType());
        }
    }

    private RiskStrategy requireStrategy(Long strategyId) {
        RiskStrategy strategy = strategyId == null ? null : strategyMapper.selectById(strategyId);
        if (strategy == null) {
            throw new ServiceException("策略不存在: " + strategyId);
        }
        return strategy;
    }

    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("策略ID不能为空");
        }
        for (Long strategyId : ids) {
            requireStrategy(strategyId);
            List<RiskStrategyVersion> versions = strategyVersionMapper.selectByStrategyId(strategyId);
            if (!versions.isEmpty()) {
                throw new ServiceException("策略已有历史版本，不允许删除: " + strategyId);
            }
        }
        return strategyMapper.deleteByIds(ids) > 0;
    }
}

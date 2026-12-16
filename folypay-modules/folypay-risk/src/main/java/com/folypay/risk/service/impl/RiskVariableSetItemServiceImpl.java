package com.folypay.risk.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskVariable;
import com.folypay.risk.domain.RiskVariableSet;
import com.folypay.risk.domain.RiskVariableSetItem;
import com.folypay.risk.domain.RiskVariableVersion;
import com.folypay.risk.domain.bo.RiskVariableSetItemBo;
import com.folypay.risk.domain.vo.RiskVariableSetItemVo;
import com.folypay.risk.mapper.RiskVariableMapper;
import com.folypay.risk.mapper.RiskVariableSetItemMapper;
import com.folypay.risk.mapper.RiskVariableSetMapper;
import com.folypay.risk.mapper.RiskVariableVersionMapper;
import com.folypay.risk.service.IRiskVariableSetItemService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 风险变量集明细服务实现。
 */
@RequiredArgsConstructor
@Service
public class RiskVariableSetItemServiceImpl extends ServiceImpl<RiskVariableSetItemMapper, RiskVariableSetItem>
    implements IRiskVariableSetItemService {

    private static final Set<String> MISSING_POLICIES = Set.of("WAIT", "MANUAL", "DEGRADE", "DEFAULT", "FAIL");

    private final RiskVariableSetItemMapper setItemMapper;
    private final RiskVariableSetMapper variableSetMapper;
    private final RiskVariableMapper variableMapper;
    private final RiskVariableVersionMapper variableVersionMapper;

    @Override
    public RiskVariableSetItemVo queryById(Long itemId) {
        return setItemMapper.selectVoById(itemId);
    }

    @Override
    public PageResult<RiskVariableSetItemVo> queryPageList(RiskVariableSetItemBo bo, PageQuery pageQuery) {
        Page<RiskVariableSetItemVo> result = setItemMapper.selectVoPage(pageQuery.build(), buildQueryWrapper(bo));
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    @Override
    public List<RiskVariableSetItemVo> queryList(RiskVariableSetItemBo bo) {
        return setItemMapper.selectVoList(buildQueryWrapper(bo));
    }

    private LambdaQueryWrapper<RiskVariableSetItem> buildQueryWrapper(RiskVariableSetItemBo bo) {
        return QueryBuilder.lambda(RiskVariableSetItem.class)
            .eqIfPresent(RiskVariableSetItem::getVariableSetId, bo.getVariableSetId())
            .eqIfPresent(RiskVariableSetItem::getVariableId, bo.getVariableId())
            .eqIfText(RiskVariableSetItem::getVariableCode, bo.getVariableCode())
            .eqIfText(RiskVariableSetItem::getVariableVersion, bo.getVariableVersion())
            .orderByAsc(RiskVariableSetItem::getSortNo)
            .orderByAsc(RiskVariableSetItem::getItemId)
            .build();
    }

    @Override
    public Boolean insertByBo(RiskVariableSetItemBo bo) {
        RiskVariableSetItem add = MapstructUtils.convert(bo, RiskVariableSetItem.class);
        validate(add);
        try {
            boolean saved = setItemMapper.insert(add) > 0;
            if (saved) {
                bo.setItemId(add.getItemId());
            }
            return saved;
        } catch (DuplicateKeyException exception) {
            throw new ServiceException("变量集中已存在相同变量编码", exception);
        }
    }

    @Override
    public Boolean updateByBo(RiskVariableSetItemBo bo) {
        if (bo.getItemId() == null) {
            throw new ServiceException("变量集明细ID不能为空");
        }
        RiskVariableSetItem existing = setItemMapper.selectById(bo.getItemId());
        if (existing == null) {
            throw new ServiceException("变量集明细不存在");
        }
        requireDraftSet(existing.getVariableSetId());
        RiskVariableSetItem update = MapstructUtils.convert(bo, RiskVariableSetItem.class);
        validate(update);
        if (!Objects.equals(existing.getVariableSetId(), update.getVariableSetId())) {
            throw new ServiceException("变量集明细归属不可修改");
        }
        return setItemMapper.updateById(update) > 0;
    }

    private void validate(RiskVariableSetItem entity) {
        if (entity == null || entity.getVariableSetId() == null || entity.getVariableId() == null
            || entity.getVariableVersionId() == null) {
            throw new ServiceException("变量集、变量和变量版本不能为空");
        }
        requireDraftSet(entity.getVariableSetId());
        RiskVariable variable = variableMapper.selectById(entity.getVariableId());
        RiskVariableVersion version = variableVersionMapper.selectById(entity.getVariableVersionId());
        if (variable == null || version == null || !Objects.equals(version.getVariableId(), entity.getVariableId())) {
            throw new ServiceException("变量或变量版本引用无效");
        }
        if (!Objects.equals(variable.getVariableCode(), entity.getVariableCode())
            || !Objects.equals(version.getVersionNo(), entity.getVariableVersion())) {
            throw new ServiceException("变量集明细的编码或版本与固定引用不一致");
        }
        if (!"Y".equals(entity.getRequiredFlag()) && !"N".equals(entity.getRequiredFlag())) {
            throw new ServiceException("必要变量标志必须为Y或N");
        }
        if (entity.getMissingPolicy() != null && !entity.getMissingPolicy().isEmpty()
            && !MISSING_POLICIES.contains(entity.getMissingPolicy())) {
            throw new ServiceException("变量集明细缺失路径不合法");
        }
    }

    private void requireDraftSet(Long variableSetId) {
        RiskVariableSet variableSet = variableSetMapper.selectById(variableSetId);
        if (variableSet == null) {
            throw new ServiceException("变量集不存在");
        }
        if (!"DRAFT".equals(variableSet.getVersionStatus())) {
            throw new ServiceException("已发布或退役变量集不可修改，请创建新版本");
        }
    }

    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        for (Long id : ids) {
            RiskVariableSetItem item = setItemMapper.selectById(id);
            if (item != null) {
                requireDraftSet(item.getVariableSetId());
            }
        }
        return setItemMapper.deleteByIds(ids) > 0;
    }
}

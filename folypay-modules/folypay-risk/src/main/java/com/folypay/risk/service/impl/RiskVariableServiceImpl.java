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
import com.folypay.risk.domain.RiskVariable;
import com.folypay.risk.domain.bo.RiskVariableBo;
import com.folypay.risk.domain.vo.RiskVariableVo;
import com.folypay.risk.mapper.RiskVariableMapper;
import com.folypay.risk.service.IRiskVariableService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 风险变量定义服务实现。
 */
@RequiredArgsConstructor
@Service
public class RiskVariableServiceImpl extends ServiceImpl<RiskVariableMapper, RiskVariable>
    implements IRiskVariableService {

    private static final Set<String> DATA_TYPES = Set.of(
        "STRING", "NUMBER", "DECIMAL", "INTEGER", "BOOLEAN", "DATETIME", "JSON");
    private static final Set<String> SOURCE_TYPES = Set.of(
        "CONTEXT", "DERIVED", "EXTERNAL", "REDIS", "OFFLINE", "MODEL");

    private final RiskVariableMapper variableMapper;

    @Override
    public RiskVariableVo queryById(Long variableId) {
        return variableMapper.selectVoById(variableId);
    }

    @Override
    public PageResult<RiskVariableVo> queryPageList(RiskVariableBo bo, PageQuery pageQuery) {
        Page<RiskVariableVo> result = variableMapper.selectVoPage(pageQuery.build(), buildQueryWrapper(bo));
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    @Override
    public List<RiskVariableVo> queryList(RiskVariableBo bo) {
        return variableMapper.selectVoList(buildQueryWrapper(bo));
    }

    private LambdaQueryWrapper<RiskVariable> buildQueryWrapper(RiskVariableBo bo) {
        return QueryBuilder.lambda(RiskVariable.class)
            .eqIfText(RiskVariable::getVariableCode, bo.getVariableCode())
            .likeIfText(RiskVariable::getVariableName, bo.getVariableName())
            .eqIfText(RiskVariable::getDataType, bo.getDataType())
            .eqIfText(RiskVariable::getSourceType, bo.getSourceType())
            .eqIfText(RiskVariable::getVariableStatus, bo.getVariableStatus())
            .eqIfPresent(RiskVariable::getOwnerId, bo.getOwnerId())
            .orderByDesc(RiskVariable::getVariableId)
            .build();
    }

    @Override
    public Boolean insertByBo(RiskVariableBo bo) {
        RiskVariable add = MapstructUtils.convert(bo, RiskVariable.class);
        validate(add);
        if (StringUtils.isBlank(add.getVariableStatus())) {
            add.setVariableStatus("DRAFT");
        }
        if (StringUtils.isBlank(add.getCurrentVersion())) {
            add.setCurrentVersion("");
        }
        if (variableMapper.selectByCode(add.getVariableCode()) != null) {
            throw new ServiceException("变量编码已存在且不得复用: " + add.getVariableCode());
        }
        try {
            boolean saved = variableMapper.insert(add) > 0;
            if (saved) {
                bo.setVariableId(add.getVariableId());
            }
            return saved;
        } catch (DuplicateKeyException exception) {
            throw new ServiceException("变量编码已存在且不得复用: " + add.getVariableCode(), exception);
        }
    }

    @Override
    public Boolean updateByBo(RiskVariableBo bo) {
        if (bo.getVariableId() == null) {
            throw new ServiceException("变量ID不能为空");
        }
        RiskVariable existing = variableMapper.selectById(bo.getVariableId());
        if (existing == null) {
            throw new ServiceException("变量不存在");
        }
        RiskVariable update = MapstructUtils.convert(bo, RiskVariable.class);
        validate(update);
        if (!Objects.equals(existing.getVariableCode(), update.getVariableCode())) {
            throw new ServiceException("变量编码不可修改或复用");
        }
        return variableMapper.updateById(update) > 0;
    }

    private void validate(RiskVariable entity) {
        if (entity == null || StringUtils.isBlank(entity.getVariableCode())
            || StringUtils.isBlank(entity.getVariableName())
            || StringUtils.isBlank(entity.getBusinessDefinition())) {
            throw new ServiceException("变量编码、名称和业务定义不能为空");
        }
        if (!DATA_TYPES.contains(entity.getDataType())) {
            throw new ServiceException("不支持的变量数据类型: " + entity.getDataType());
        }
        if (!SOURCE_TYPES.contains(entity.getSourceType())) {
            throw new ServiceException("不支持的变量来源类型: " + entity.getSourceType());
        }
    }

    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        throw new ServiceException("变量定义不允许删除，编码不得复用；请改为停用或废弃");
    }
}

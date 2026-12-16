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
import com.folypay.risk.core.variable.VariableDependencyValidator;
import com.folypay.risk.domain.RiskVariable;
import com.folypay.risk.domain.RiskVariableLineage;
import com.folypay.risk.domain.RiskVariableVersion;
import com.folypay.risk.domain.bo.RiskVariableLineageBo;
import com.folypay.risk.domain.vo.RiskVariableDependencyVo;
import com.folypay.risk.domain.vo.RiskVariableImpactVo;
import com.folypay.risk.domain.vo.RiskVariableLineageVo;
import com.folypay.risk.mapper.RiskVariableLineageMapper;
import com.folypay.risk.mapper.RiskVariableMapper;
import com.folypay.risk.mapper.RiskVariableVersionMapper;
import com.folypay.risk.service.IRiskVariableLineageService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 风险变量血缘服务实现。
 */
@RequiredArgsConstructor
@Service
public class RiskVariableLineageServiceImpl extends ServiceImpl<RiskVariableLineageMapper, RiskVariableLineage>
    implements IRiskVariableLineageService {

    private static final Set<String> SOURCE_TYPES = Set.of("DATASOURCE", "VARIABLE", "MODEL");
    private static final Set<String> TARGET_TYPES = Set.of("VARIABLE", "STRATEGY", "MODEL", "VARIABLE_SET");
    private static final Set<String> RELATION_TYPES = Set.of("INPUT", "DERIVE", "TRAIN", "REFERENCE");

    private final RiskVariableLineageMapper lineageMapper;
    private final RiskVariableVersionMapper variableVersionMapper;
    private final RiskVariableMapper variableMapper;
    private final VariableDependencyValidator dependencyValidator;

    @Override
    public RiskVariableLineageVo queryById(Long lineageId) {
        return lineageMapper.selectVoById(lineageId);
    }

    @Override
    public PageResult<RiskVariableLineageVo> queryPageList(RiskVariableLineageBo bo, PageQuery pageQuery) {
        Page<RiskVariableLineageVo> result = lineageMapper.selectVoPage(pageQuery.build(), buildQueryWrapper(bo));
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    @Override
    public List<RiskVariableLineageVo> queryList(RiskVariableLineageBo bo) {
        return lineageMapper.selectVoList(buildQueryWrapper(bo));
    }

    private LambdaQueryWrapper<RiskVariableLineage> buildQueryWrapper(RiskVariableLineageBo bo) {
        return QueryBuilder.lambda(RiskVariableLineage.class)
            .eqIfPresent(RiskVariableLineage::getVariableVersionId, bo.getVariableVersionId())
            .eqIfText(RiskVariableLineage::getSourceType, bo.getSourceType())
            .eqIfText(RiskVariableLineage::getSourceCode, bo.getSourceCode())
            .eqIfText(RiskVariableLineage::getTargetType, bo.getTargetType())
            .eqIfText(RiskVariableLineage::getTargetCode, bo.getTargetCode())
            .orderByAsc(RiskVariableLineage::getLineageId)
            .build();
    }

    @Override
    public Boolean insertByBo(RiskVariableLineageBo bo) {
        RiskVariableLineage add = MapstructUtils.convert(bo, RiskVariableLineage.class);
        validate(add);
        RiskVariableVersion version = variableVersionMapper.selectById(add.getVariableVersionId());
        if (version == null) {
            throw new ServiceException("血缘所属变量版本不存在");
        }
        RiskVariable owner = variableMapper.selectById(version.getVariableId());
        boolean changesFrozenCalculation = ("PUBLISHED".equals(version.getVersionStatus())
            || "RETIRED".equals(version.getVersionStatus()))
            && "VARIABLE".equals(add.getTargetType())
            && owner != null && owner.getVariableCode().equals(add.getTargetCode());
        if (changesFrozenCalculation) {
            throw new ServiceException("已发布或退役变量版本的计算血缘不可修改");
        }
        dependencyValidator.assertNoCycle(lineageMapper.selectGraph(), add);
        try {
            boolean saved = lineageMapper.insert(add) > 0;
            if (saved) {
                bo.setLineageId(add.getLineageId());
            }
            return saved;
        } catch (DuplicateKeyException exception) {
            throw new ServiceException("相同来源、目标和版本的血缘已存在", exception);
        }
    }

    private void validate(RiskVariableLineage entity) {
        if (entity == null || entity.getVariableVersionId() == null
            || StringUtils.isBlank(entity.getSourceCode()) || StringUtils.isBlank(entity.getTargetCode())) {
            throw new ServiceException("血缘变量版本、来源编码和目标编码不能为空");
        }
        if (!SOURCE_TYPES.contains(entity.getSourceType()) || !TARGET_TYPES.contains(entity.getTargetType())) {
            throw new ServiceException("血缘来源或目标类型不合法");
        }
        if (!RELATION_TYPES.contains(entity.getRelationType())) {
            throw new ServiceException("血缘关系类型不合法");
        }
    }

    @Override
    public Boolean updateByBo(RiskVariableLineageBo bo) {
        throw new ServiceException("血缘不可修改，请随新变量版本追加");
    }

    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        throw new ServiceException("历史血缘不允许删除");
    }

    @Override
    public RiskVariableImpactVo queryDownstreamImpact(String variableCode) {
        if (StringUtils.isBlank(variableCode)) {
            throw new ServiceException("变量编码不能为空");
        }
        List<RiskVariableLineage> affected = dependencyValidator.downstream(lineageMapper.selectGraph(), variableCode);
        Map<String, RiskVariableDependencyVo> nodes = new LinkedHashMap<>();
        for (RiskVariableLineage lineage : affected) {
            RiskVariableDependencyVo node = new RiskVariableDependencyVo(
                lineage.getTargetType(), lineage.getTargetCode(), lineage.getTargetVersion());
            nodes.putIfAbsent(lineage.getTargetType() + ':' + lineage.getTargetCode() + ':'
                + lineage.getTargetVersion(), node);
        }
        return new RiskVariableImpactVo(variableCode, List.copyOf(nodes.values()),
            MapstructUtils.convert(affected, RiskVariableLineageVo.class));
    }
}

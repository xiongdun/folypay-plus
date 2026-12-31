package com.folypay.risk.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.core.cache.RiskDecisionArtifactCache;
import com.folypay.risk.domain.RiskVariableSet;
import com.folypay.risk.domain.RiskVariableSetItem;
import com.folypay.risk.domain.RiskVariableVersion;
import com.folypay.risk.domain.bo.RiskVariableLineageBo;
import com.folypay.risk.domain.bo.RiskVariableSetBo;
import com.folypay.risk.domain.vo.RiskVariableSetVo;
import com.folypay.risk.mapper.RiskVariableSetItemMapper;
import com.folypay.risk.mapper.RiskVariableSetMapper;
import com.folypay.risk.mapper.RiskVariableVersionMapper;
import com.folypay.risk.service.IRiskVariableLineageService;
import com.folypay.risk.service.IRiskVariableSetService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 风险变量集版本服务实现。
 */
@RequiredArgsConstructor
@Service
public class RiskVariableSetServiceImpl extends ServiceImpl<RiskVariableSetMapper, RiskVariableSet>
    implements IRiskVariableSetService {

    private static final Set<String> PURPOSES = Set.of("RULE", "STRATEGY", "MODEL");

    private final RiskVariableSetMapper variableSetMapper;
    private final RiskVariableSetItemMapper setItemMapper;
    private final RiskVariableVersionMapper variableVersionMapper;
    private final IRiskVariableLineageService lineageService;

    @Autowired(required = false)
    private RiskDecisionArtifactCache decisionArtifactCache;

    @Override
    public RiskVariableSetVo queryById(Long variableSetId) {
        return variableSetMapper.selectVoById(variableSetId);
    }

    @Override
    public PageResult<RiskVariableSetVo> queryPageList(RiskVariableSetBo bo, PageQuery pageQuery) {
        Page<RiskVariableSetVo> result = variableSetMapper.selectVoPage(pageQuery.build(), buildQueryWrapper(bo));
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    @Override
    public List<RiskVariableSetVo> queryList(RiskVariableSetBo bo) {
        return variableSetMapper.selectVoList(buildQueryWrapper(bo));
    }

    private LambdaQueryWrapper<RiskVariableSet> buildQueryWrapper(RiskVariableSetBo bo) {
        return QueryBuilder.lambda(RiskVariableSet.class)
            .eqIfText(RiskVariableSet::getSetCode, bo.getSetCode())
            .eqIfText(RiskVariableSet::getVersionNo, bo.getVersionNo())
            .eqIfText(RiskVariableSet::getPurpose, bo.getPurpose())
            .eqIfText(RiskVariableSet::getVersionStatus, bo.getVersionStatus())
            .orderByDesc(RiskVariableSet::getVariableSetId)
            .build();
    }

    @Override
    public Boolean insertByBo(RiskVariableSetBo bo) {
        RiskVariableSet add = MapstructUtils.convert(bo, RiskVariableSet.class);
        validate(add);
        add.setVersionStatus("DRAFT");
        add.setArtifactHash("");
        try {
            boolean saved = variableSetMapper.insert(add) > 0;
            if (saved) {
                bo.setVariableSetId(add.getVariableSetId());
            }
            return saved;
        } catch (DuplicateKeyException exception) {
            throw new ServiceException("变量集编码和版本已存在", exception);
        }
    }

    @Override
    public Boolean updateByBo(RiskVariableSetBo bo) {
        if (bo.getVariableSetId() == null) {
            throw new ServiceException("变量集ID不能为空");
        }
        RiskVariableSet existing = requireSet(bo.getVariableSetId());
        ensureDraft(existing);
        RiskVariableSet update = MapstructUtils.convert(bo, RiskVariableSet.class);
        validate(update);
        if (!Objects.equals(existing.getSetCode(), update.getSetCode())
            || !Objects.equals(existing.getVersionNo(), update.getVersionNo())) {
            throw new ServiceException("变量集编码和版本号不可修改");
        }
        update.setVersionStatus(existing.getVersionStatus());
        update.setArtifactHash(existing.getArtifactHash());
        return variableSetMapper.updateById(update) > 0;
    }

    private void validate(RiskVariableSet entity) {
        if (entity == null || StringUtils.isBlank(entity.getSetCode())
            || StringUtils.isBlank(entity.getSetName()) || StringUtils.isBlank(entity.getVersionNo())) {
            throw new ServiceException("变量集编码、名称和版本号不能为空");
        }
        if (!PURPOSES.contains(entity.getPurpose())) {
            throw new ServiceException("变量集用途不合法");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskVariableSetVo publish(Long variableSetId) {
        RiskVariableSet variableSet = requireSet(variableSetId);
        if ("PUBLISHED".equals(variableSet.getVersionStatus())) {
            return MapstructUtils.convert(variableSet, RiskVariableSetVo.class);
        }
        ensureDraft(variableSet);
        List<RiskVariableSetItem> items = setItemMapper.selectBySetId(variableSetId);
        if (items.isEmpty()) {
            throw new ServiceException("空变量集不允许发布");
        }
        for (RiskVariableSetItem item : items) {
            RiskVariableVersion version = variableVersionMapper.selectById(item.getVariableVersionId());
            if (version == null || !Objects.equals(version.getVariableId(), item.getVariableId())
                || !Objects.equals(version.getVersionNo(), item.getVariableVersion())) {
                throw new ServiceException("变量集明细引用的变量版本无效: " + item.getVariableCode());
            }
            if (!"PUBLISHED".equals(version.getVersionStatus())) {
                throw new ServiceException("变量版本尚未发布: " + item.getVariableCode() + ':' + item.getVariableVersion());
            }
        }
        variableSet.setArtifactHash(calculateArtifactHash(variableSet, items));
        variableSet.setVersionStatus("PUBLISHED");
        if (variableSetMapper.updateById(variableSet) <= 0) {
            throw new ServiceException("变量集发布失败");
        }
        for (RiskVariableSetItem item : items) {
            RiskVariableLineageBo lineage = new RiskVariableLineageBo();
            lineage.setVariableVersionId(item.getVariableVersionId());
            lineage.setSourceType("VARIABLE");
            lineage.setSourceId(item.getVariableId());
            lineage.setSourceCode(item.getVariableCode());
            lineage.setSourceVersion(item.getVariableVersion());
            lineage.setTargetType("VARIABLE_SET");
            lineage.setTargetId(variableSetId);
            lineage.setTargetCode(variableSet.getSetCode());
            lineage.setTargetVersion(variableSet.getVersionNo());
            lineage.setRelationType("REFERENCE");
            lineageService.insertByBo(lineage);
        }
        if (decisionArtifactCache != null) {
            decisionArtifactCache.advanceEpoch("variable-set-published:" + variableSetId);
        }
        return MapstructUtils.convert(variableSet, RiskVariableSetVo.class);
    }

    private String calculateArtifactHash(RiskVariableSet variableSet, List<RiskVariableSetItem> items) {
        StringBuilder canonical = new StringBuilder();
        appendValue(canonical, variableSet.getSetCode());
        appendValue(canonical, variableSet.getVersionNo());
        items.stream()
            .sorted(Comparator.comparing(RiskVariableSetItem::getSortNo,
                Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(RiskVariableSetItem::getItemId, Comparator.nullsFirst(Comparator.naturalOrder())))
            .forEach(item -> {
                appendValue(canonical, item.getVariableCode());
                appendValue(canonical, item.getVariableVersion());
                appendValue(canonical, item.getVariableVersionId());
                appendValue(canonical, item.getAliasName());
                appendValue(canonical, item.getSortNo());
                appendValue(canonical, item.getRequiredFlag());
                appendValue(canonical, item.getMissingPolicy());
            });
        return EncryptUtils.encryptBySha256(canonical.toString());
    }

    private void appendValue(StringBuilder target, Object value) {
        String text = Objects.toString(value, "");
        target.append(text.length()).append(':').append(text).append('|');
    }

    private RiskVariableSet requireSet(Long variableSetId) {
        RiskVariableSet variableSet = variableSetMapper.selectById(variableSetId);
        if (variableSet == null) {
            throw new ServiceException("变量集不存在");
        }
        return variableSet;
    }

    private void ensureDraft(RiskVariableSet variableSet) {
        if (!"DRAFT".equals(variableSet.getVersionStatus())) {
            throw new ServiceException("已发布或退役变量集不可修改，请创建新版本");
        }
    }

    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        for (Long id : ids) {
            if (!"DRAFT".equals(requireSet(id).getVersionStatus())) {
                throw new ServiceException("已发布或退役变量集不允许删除");
            }
        }
        return variableSetMapper.deleteByIds(ids) > 0;
    }
}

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
import com.folypay.risk.core.cache.RiskDecisionArtifactCache;
import com.folypay.risk.core.variable.DerivedExpressionParser;
import com.folypay.risk.core.variable.VariableDependencyValidator;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;
import com.folypay.risk.domain.RiskVariable;
import com.folypay.risk.domain.RiskVariableVersion;
import com.folypay.risk.domain.bo.RiskVariableVersionBo;
import com.folypay.risk.domain.vo.RiskVariableVersionVo;
import com.folypay.risk.mapper.RiskVariableLineageMapper;
import com.folypay.risk.mapper.RiskVariableMapper;
import com.folypay.risk.mapper.RiskVariableVersionMapper;
import com.folypay.risk.service.IRiskVariableVersionService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 风险变量版本服务实现。
 */
@RequiredArgsConstructor
@Service
public class RiskVariableVersionServiceImpl extends ServiceImpl<RiskVariableVersionMapper, RiskVariableVersion>
    implements IRiskVariableVersionService {

    private static final int MAX_VERSION_CONFLICT_RETRIES = 8;
    private static final Set<String> DATA_TYPES = Set.of(
        "STRING", "NUMBER", "DECIMAL", "INTEGER", "BOOLEAN", "DATETIME", "JSON");
    private static final Set<String> SOURCE_TYPES = Set.of(
        "CONTEXT", "DERIVED", "EXTERNAL", "REDIS", "OFFLINE", "MODEL");
    private static final Set<String> WINDOW_TYPES = Set.of("NONE", "FIXED", "SLIDING");
    private static final Set<String> WINDOW_UNITS = Set.of("NONE", "DAY", "HOUR", "MINUTE");
    private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();

    private final RiskVariableVersionMapper variableVersionMapper;
    private final RiskVariableMapper variableMapper;
    private final RiskVariableLineageMapper lineageMapper;
    private final VariableDependencyValidator dependencyValidator;

    @Autowired(required = false)
    private RiskDecisionArtifactCache decisionArtifactCache;

    @Override
    public RiskVariableVersionVo queryById(Long variableVersionId) {
        return variableVersionMapper.selectVoById(variableVersionId);
    }

    @Override
    public PageResult<RiskVariableVersionVo> queryPageList(RiskVariableVersionBo bo, PageQuery pageQuery) {
        Page<RiskVariableVersionVo> result = variableVersionMapper.selectVoPage(
            pageQuery.build(), buildQueryWrapper(bo));
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    @Override
    public List<RiskVariableVersionVo> queryList(RiskVariableVersionBo bo) {
        return variableVersionMapper.selectVoList(buildQueryWrapper(bo));
    }

    @Override
    public List<RiskVariableVersionVo> queryByVariableId(Long variableId) {
        return MapstructUtils.convert(variableVersionMapper.selectByVariableId(variableId),
            RiskVariableVersionVo.class);
    }

    private LambdaQueryWrapper<RiskVariableVersion> buildQueryWrapper(RiskVariableVersionBo bo) {
        return QueryBuilder.lambda(RiskVariableVersion.class)
            .eqIfPresent(RiskVariableVersion::getVariableId, bo.getVariableId())
            .eqIfText(RiskVariableVersion::getVersionNo, bo.getVersionNo())
            .eqIfText(RiskVariableVersion::getSourceType, bo.getSourceType())
            .eqIfText(RiskVariableVersion::getVersionStatus, bo.getVersionStatus())
            .orderByDesc(RiskVariableVersion::getVariableVersionId)
            .build();
    }

    @Override
    public RiskVariableVersionVo createNewVersion(RiskVariableVersionBo bo) {
        if (bo.getVariableId() == null || variableMapper.selectById(bo.getVariableId()) == null) {
            throw new ServiceException("变量不存在，无法创建版本");
        }
        RiskVariableVersion candidate = MapstructUtils.convert(bo, RiskVariableVersion.class);
        candidate.setVariableVersionId(null);
        candidate.setVersionStatus("DRAFT");
        validate(candidate);
        boolean automaticVersion = StringUtils.isBlank(candidate.getVersionNo());
        for (int attempt = 0; attempt < MAX_VERSION_CONFLICT_RETRIES; attempt++) {
            if (automaticVersion) {
                candidate.setVersionNo(nextVersion(candidate.getVariableId()));
            }
            try {
                if (variableVersionMapper.insert(candidate) <= 0) {
                    throw new ServiceException("变量版本保存失败");
                }
                bo.setVariableVersionId(candidate.getVariableVersionId());
                bo.setVersionNo(candidate.getVersionNo());
                return MapstructUtils.convert(candidate, RiskVariableVersionVo.class);
            } catch (DuplicateKeyException exception) {
                RiskVariableVersion existing = variableVersionMapper.selectByVersion(
                    candidate.getVariableId(), candidate.getVersionNo());
                if (existing != null && sameDefinition(existing, candidate)) {
                    bo.setVariableVersionId(existing.getVariableVersionId());
                    bo.setVersionNo(existing.getVersionNo());
                    return MapstructUtils.convert(existing, RiskVariableVersionVo.class);
                }
                if (!automaticVersion) {
                    throw new ServiceException("变量版本号已存在且计算口径不同: " + candidate.getVersionNo(), exception);
                }
                candidate.setVariableVersionId(null);
            }
        }
        throw new ServiceException("并发分配变量版本号失败，请重试");
    }

    @Override
    public Boolean insertByBo(RiskVariableVersionBo bo) {
        return createNewVersion(bo) != null;
    }

    private String nextVersion(Long variableId) {
        long maximum = 0;
        for (RiskVariableVersion version : variableVersionMapper.selectByVariableId(variableId)) {
            String value = version.getVersionNo();
            if (value != null && value.matches("V?\\d+")) {
                maximum = Math.max(maximum, Long.parseLong(value.startsWith("V") ? value.substring(1) : value));
            }
        }
        return "V" + (maximum + 1);
    }

    @Override
    public Boolean updateByBo(RiskVariableVersionBo bo) {
        if (bo.getVariableVersionId() == null) {
            throw new ServiceException("变量版本ID不能为空");
        }
        RiskVariableVersion existing = variableVersionMapper.selectById(bo.getVariableVersionId());
        if (existing == null) {
            throw new ServiceException("变量版本不存在");
        }
        if (isFrozen(existing.getVersionStatus())) {
            throw new ServiceException("已发布或退役变量版本不可修改");
        }
        RiskVariableVersion update = MapstructUtils.convert(bo, RiskVariableVersion.class);
        validate(update);
        if (!Objects.equals(existing.getVariableId(), update.getVariableId())
            || !Objects.equals(existing.getVersionNo(), update.getVersionNo())) {
            throw new ServiceException("变量归属和版本号不可修改");
        }
        if (!Objects.equals(existing.getVersionStatus(), update.getVersionStatus())) {
            throw new ServiceException("变量版本状态变更必须通过发布流程");
        }
        if (!sameDefinition(existing, update)) {
            throw new ServiceException("计算口径或统计窗口变更必须创建新版本");
        }
        return variableVersionMapper.updateById(update) > 0;
    }

    private void validate(RiskVariableVersion entity) {
        if (entity == null || entity.getVariableId() == null || StringUtils.isBlank(entity.getEngineVersion())) {
            throw new ServiceException("变量、计算引擎版本不能为空");
        }
        if (!DATA_TYPES.contains(entity.getDataType()) || !SOURCE_TYPES.contains(entity.getSourceType())) {
            throw new ServiceException("变量版本的数据类型或来源类型不合法");
        }
        if (!WINDOW_TYPES.contains(entity.getWindowType()) || !WINDOW_UNITS.contains(entity.getWindowUnit())) {
            throw new ServiceException("变量版本统计窗口不合法");
        }
        if ("NONE".equals(entity.getWindowType())) {
            if (!"NONE".equals(entity.getWindowUnit())) {
                throw new ServiceException("无统计窗口时窗口单位必须为NONE");
            }
        } else if (entity.getWindowValue() == null || entity.getWindowValue() <= 0
            || "NONE".equals(entity.getWindowUnit())) {
            throw new ServiceException("统计窗口长度和单位必须有效");
        }
        if (entity.getExpireTime() != null && entity.getEffectiveTime() != null
            && !entity.getExpireTime().isAfter(entity.getEffectiveTime())) {
            throw new ServiceException("变量版本失效时间必须晚于生效时间");
        }
        if ("DERIVED".equals(entity.getSourceType()) && StringUtils.isNotBlank(entity.getCalcLogic())) {
            try {
                Object logic = JSON_MAPPER.readValue(entity.getCalcLogic(), new TypeReference<Object>() {
                });
                if (!(logic instanceof java.util.Map<?, ?> map)) {
                    throw new ServiceException("派生变量计算口径必须为JSON对象");
                }
                DerivedExpressionParser.parseLogic(map);
            } catch (ServiceException exception) {
                throw exception;
            } catch (RuntimeException exception) {
                throw new ServiceException("派生变量表达式非法: " + exception.getMessage(), exception);
            }
        }
    }

    private boolean sameDefinition(RiskVariableVersion left, RiskVariableVersion right) {
        return definitionValues(left).equals(definitionValues(right));
    }

    private List<Object> definitionValues(RiskVariableVersion value) {
        return Arrays.asList(value.getVariableId(), value.getVersionNo(), value.getSourceType(),
            value.getSourceCode(), value.getDataType(), value.getNumericPrecision(), value.getNumericScale(),
            value.getCalcLogic(), value.getWindowType(), value.getWindowValue(), value.getWindowUnit(),
            value.getEngineVersion(), value.getOnlineImplHash(), value.getOfflineImplHash(),
            value.getConsistencyTolerance(), value.getNullRateThreshold(), value.getFreshnessThresholdMs(),
            value.getDriftThreshold(), value.getMissingPolicy(), value.getDefaultValue(),
            value.getValidationStatus(), value.getValidationReport(), value.getEffectiveTime(), value.getExpireTime());
    }

    private boolean isFrozen(String status) {
        return "PUBLISHED".equals(status) || "RETIRED".equals(status);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskVariableVersionVo publish(Long variableVersionId) {
        RiskVariableVersion version = variableVersionMapper.selectById(variableVersionId);
        if (version == null) {
            throw new ServiceException("变量版本不存在");
        }
        dependencyValidator.assertAcyclic(lineageMapper.selectList(QueryBuilder.lambda(
            com.folypay.risk.domain.RiskVariableLineage.class).build()));
        boolean changed = !"PUBLISHED".equals(version.getVersionStatus());
        if (changed) {
            version.setVersionStatus("PUBLISHED");
            if (variableVersionMapper.updateById(version) <= 0) {
                throw new ServiceException("变量版本发布失败");
            }
            RiskVariable variable = variableMapper.selectById(version.getVariableId());
            if (variable == null) {
                throw new ServiceException("变量不存在，无法发布版本");
            }
            variable.setCurrentVersion(version.getVersionNo());
            variable.setVariableStatus("ENABLED");
            variableMapper.updateById(variable);
        }
        if (changed && decisionArtifactCache != null) {
            decisionArtifactCache.advanceEpoch("variable-published:" + variableVersionId);
        }
        return MapstructUtils.convert(version, RiskVariableVersionVo.class);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskVariableVersionVo retire(Long variableVersionId, String reason) {
        if (StringUtils.isBlank(reason)) {
            throw new ServiceException("变量版本退役原因不能为空");
        }
        RiskVariableVersion version = variableVersionMapper.selectById(variableVersionId);
        if (version == null) {
            throw new ServiceException("变量版本不存在");
        }
        if ("RETIRED".equals(version.getVersionStatus())) {
            return MapstructUtils.convert(version, RiskVariableVersionVo.class);
        }
        if (!"PUBLISHED".equals(version.getVersionStatus())) {
            throw new ServiceException("仅已发布变量版本可以退役");
        }
        version.setVersionStatus("RETIRED");
        String trace = "RETIRED: " + reason.trim();
        String remark = StringUtils.isBlank(version.getRemark()) ? trace : version.getRemark() + " | " + trace;
        version.setRemark(remark.length() <= 500 ? remark : remark.substring(remark.length() - 500));
        if (variableVersionMapper.updateById(version) <= 0) {
            throw new ServiceException("变量版本退役失败");
        }
        RiskVariable variable = variableMapper.selectById(version.getVariableId());
        if (variable != null && Objects.equals(variable.getCurrentVersion(), version.getVersionNo())) {
            variable.setCurrentVersion("");
            variable.setVariableStatus("DISABLED");
            if (variableMapper.updateById(variable) <= 0) {
                throw new ServiceException("变量当前版本退役状态保存失败");
            }
        }
        if (decisionArtifactCache != null) {
            decisionArtifactCache.advanceEpoch("variable-retired:" + variableVersionId);
        }
        return MapstructUtils.convert(version, RiskVariableVersionVo.class);
    }

    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        throw new ServiceException("变量历史版本不允许删除");
    }
}

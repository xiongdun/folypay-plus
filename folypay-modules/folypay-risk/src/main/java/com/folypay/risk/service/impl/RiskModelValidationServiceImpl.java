package com.folypay.risk.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.core.cache.RiskDecisionArtifactCache;
import com.folypay.risk.domain.RiskModelValidation;
import com.folypay.risk.domain.RiskModelVersion;
import com.folypay.risk.domain.bo.RiskModelValidationBo;
import com.folypay.risk.domain.vo.RiskModelValidationVo;
import com.folypay.risk.mapper.RiskModelValidationMapper;
import com.folypay.risk.mapper.RiskModelVersionMapper;
import com.folypay.risk.service.IRiskModelValidationService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** 风险模型独立验证记录服务实现。 */
@Service
@RequiredArgsConstructor
public class RiskModelValidationServiceImpl extends ServiceImpl<RiskModelValidationMapper, RiskModelValidation>
    implements IRiskModelValidationService {

    private static final Set<String> EDITABLE_VERSION_STATUSES = Set.of("DRAFT", "VALIDATING", "PENDING_APPROVAL", "REJECTED");
    private final RiskModelValidationMapper validationMapper;
    private final RiskModelVersionMapper modelVersionMapper;

    @Autowired(required = false)
    private RiskDecisionArtifactCache decisionArtifactCache;

    @Override
    public RiskModelValidationVo queryById(Long validationId) {
        return validationMapper.selectVoById(validationId);
    }

    @Override
    public PageResult<RiskModelValidationVo> queryPageList(RiskModelValidationBo bo, PageQuery pageQuery) {
        Page<RiskModelValidationVo> result = validationMapper.selectVoPage(pageQuery.build(), buildQueryWrapper(bo));
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    @Override
    public List<RiskModelValidationVo> queryList(RiskModelValidationBo bo) {
        return validationMapper.selectVoList(buildQueryWrapper(bo));
    }

    @Override
    public List<RiskModelValidationVo> queryByVersionId(Long modelVersionId) {
        return MapstructUtils.convert(validationMapper.selectList(QueryBuilder.lambda(RiskModelValidation.class)
            .eq(RiskModelValidation::getModelVersionId, modelVersionId)
            .orderByDesc(RiskModelValidation::getValidationId).build()), RiskModelValidationVo.class);
    }

    private LambdaQueryWrapper<RiskModelValidation> buildQueryWrapper(RiskModelValidationBo bo) {
        return QueryBuilder.lambda(RiskModelValidation.class)
            .eqIfPresent(RiskModelValidation::getModelVersionId, bo.getModelVersionId())
            .eqIfText(RiskModelValidation::getValidationNo, bo.getValidationNo())
            .eqIfText(RiskModelValidation::getValidationStatus, bo.getValidationStatus())
            .orderByDesc(RiskModelValidation::getValidationId).build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskModelValidationVo insertByBo(RiskModelValidationBo bo) {
        RiskModelVersion version = requireEditableVersion(bo.getModelVersionId());
        RiskModelValidation validation = MapstructUtils.convert(bo, RiskModelValidation.class);
        validation.setValidationId(null);
        validation.setDeveloperId(version.getDeveloperId());
        validation.setIndependentFlag(!Objects.equals(validation.getValidatorId(), version.getDeveloperId()) ? "Y" : "N");
        if ("PASSED".equals(validation.getValidationStatus()) && validation.getValidatedTime() == null) {
            validation.setValidatedTime(LocalDateTime.now());
        }
        try {
            if (validationMapper.insert(validation) <= 0) {
                throw new ServiceException("模型验证记录保存失败");
            }
        } catch (DuplicateKeyException exception) {
            throw new ServiceException("模型验证记录编号已存在: " + bo.getValidationNo(), exception);
        }
        bo.setValidationId(validation.getValidationId());
        bo.setDeveloperId(validation.getDeveloperId());
        advanceEpoch("model-validation-created:" + validation.getModelVersionId());
        return MapstructUtils.convert(validation, RiskModelValidationVo.class);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateByBo(RiskModelValidationBo bo) {
        RiskModelValidation existing = bo.getValidationId() == null ? null : validationMapper.selectById(bo.getValidationId());
        if (existing == null) {
            throw new ServiceException("模型验证记录不存在");
        }
        if (!"INCOMPLETE".equals(existing.getValidationStatus())) {
            throw new ServiceException("已完成或已失败的验证记录不可覆盖，请追加新记录");
        }
        RiskModelVersion version = requireEditableVersion(existing.getModelVersionId());
        RiskModelValidation update = MapstructUtils.convert(bo, RiskModelValidation.class);
        if (!Objects.equals(existing.getModelVersionId(), update.getModelVersionId())
            || !Objects.equals(existing.getValidationNo(), update.getValidationNo())) {
            throw new ServiceException("验证编号和模型版本不可修改");
        }
        update.setDeveloperId(version.getDeveloperId());
        update.setIndependentFlag(!Objects.equals(update.getValidatorId(), version.getDeveloperId()) ? "Y" : "N");
        boolean updated = validationMapper.updateById(update) > 0;
        if (updated) {
            advanceEpoch("model-validation-updated:" + existing.getModelVersionId());
        }
        return updated;
    }

    private void advanceEpoch(String reason) {
        if (decisionArtifactCache != null) {
            decisionArtifactCache.advanceEpoch(reason);
        }
    }

    private RiskModelVersion requireEditableVersion(Long modelVersionId) {
        RiskModelVersion version = modelVersionId == null ? null : modelVersionMapper.selectById(modelVersionId);
        if (version == null) {
            throw new ServiceException("模型版本不存在: " + modelVersionId);
        }
        if (!EDITABLE_VERSION_STATUSES.contains(version.getVersionStatus())) {
            throw new ServiceException("已批准、部署或退役版本不能追加或修改验证记录");
        }
        return version;
    }

    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        throw new ServiceException("模型验证历史不允许删除");
    }
}

package com.folypay.risk.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskModel;
import com.folypay.risk.domain.RiskModelVersion;
import com.folypay.risk.domain.bo.RiskModelBo;
import com.folypay.risk.domain.vo.RiskModelVo;
import com.folypay.risk.mapper.RiskModelMapper;
import com.folypay.risk.mapper.RiskModelVersionMapper;
import com.folypay.risk.service.IRiskModelService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/** 风险模型主档服务实现。 */
@Service
@RequiredArgsConstructor
public class RiskModelServiceImpl extends ServiceImpl<RiskModelMapper, RiskModel> implements IRiskModelService {

    private static final Set<String> SUPPORTED_ALGORITHM_TYPES = Set.of("SCORECARD", "PMML", "ML_SERVICE");

    private final RiskModelMapper modelMapper;
    private final RiskModelVersionMapper modelVersionMapper;

    @Override
    public RiskModelVo queryById(Long modelId) {
        return modelMapper.selectVoById(modelId);
    }

    @Override
    public PageResult<RiskModelVo> queryPageList(RiskModelBo bo, PageQuery pageQuery) {
        Page<RiskModelVo> result = modelMapper.selectVoPage(pageQuery.build(), buildQueryWrapper(bo));
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    @Override
    public List<RiskModelVo> queryList(RiskModelBo bo) {
        return modelMapper.selectVoList(buildQueryWrapper(bo));
    }

    private LambdaQueryWrapper<RiskModel> buildQueryWrapper(RiskModelBo bo) {
        return QueryBuilder.lambda(RiskModel.class)
            .eqIfText(RiskModel::getModelCode, bo.getModelCode())
            .likeIfText(RiskModel::getModelName, bo.getModelName())
            .eqIfText(RiskModel::getSceneCode, bo.getSceneCode())
            .eqIfText(RiskModel::getModelStatus, bo.getModelStatus())
            .orderByDesc(RiskModel::getModelId).build();
    }

    @Override
    public RiskModelVo register(RiskModelBo bo) {
        RiskModel model = MapstructUtils.convert(bo, RiskModel.class);
        model.setModelId(null);
        model.setCurrentVersion("");
        model.setChampionVersionId(null);
        model.setModelStatus("DRAFT");
        String algorithmType = validateAlgorithmType(model.getAlgorithmType());
        model.setAlgorithmType(algorithmType);
        try {
            if (modelMapper.insert(model) <= 0) {
                throw new ServiceException("模型主档保存失败");
            }
        } catch (DuplicateKeyException exception) {
            throw new ServiceException("模型编码已存在且不得复用: " + model.getModelCode(), exception);
        }
        bo.setModelId(model.getModelId());
        return MapstructUtils.convert(model, RiskModelVo.class);
    }

    @Override
    public Boolean updateByBo(RiskModelBo bo) {
        RiskModel existing = requireModel(bo.getModelId());
        if (!"DRAFT".equals(existing.getModelStatus())) {
            throw new ServiceException("仅草稿模型允许修改主档，模型变更请通过新版本治理");
        }
        if (!Objects.equals(existing.getModelCode(), bo.getModelCode())) {
            throw new ServiceException("模型编码不可修改或复用");
        }
        existing.setModelName(bo.getModelName());
        existing.setModelPurpose(bo.getModelPurpose());
        existing.setSceneCode(bo.getSceneCode());
        existing.setAlgorithmType(validateAlgorithmType(bo.getAlgorithmType()));
        existing.setOwnerId(bo.getOwnerId());
        existing.setDescription(bo.getDescription());
        existing.setRemark(bo.getRemark());
        return modelMapper.updateById(existing) > 0;
    }

    private String validateAlgorithmType(String algorithmType) {
        String normalized = algorithmType == null ? "" : algorithmType.trim().toUpperCase(Locale.ROOT);
        if (!SUPPORTED_ALGORITHM_TYPES.contains(normalized)) {
            throw new ServiceException("不支持的模型算法类型: " + algorithmType
                + "，仅支持 SCORECARD/PMML/ML_SERVICE");
        }
        return normalized;
    }

    private RiskModel requireModel(Long modelId) {
        RiskModel model = modelId == null ? null : modelMapper.selectById(modelId);
        if (model == null) {
            throw new ServiceException("模型不存在: " + modelId);
        }
        return model;
    }

    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        if (ids == null || ids.isEmpty()) {
            return false;
        }
        for (Long modelId : ids) {
            RiskModel model = requireModel(modelId);
            Long versions = modelVersionMapper.selectCount(QueryBuilder.lambda(RiskModelVersion.class)
                .eq(RiskModelVersion::getModelId, modelId).build());
            if (!"DRAFT".equals(model.getModelStatus()) || versions > 0) {
                throw new ServiceException("存在版本或已部署的模型主档不允许删除: " + modelId);
            }
        }
        return modelMapper.deleteByIds(ids) > 0;
    }
}

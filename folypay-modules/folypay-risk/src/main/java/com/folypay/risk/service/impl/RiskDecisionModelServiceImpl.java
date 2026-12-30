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
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.bo.RiskDecisionModelBo;
import com.folypay.risk.domain.vo.RiskDecisionModelVo;
import com.folypay.risk.mapper.RiskDecisionModelMapper;
import com.folypay.risk.service.IRiskDecisionModelService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;

/**
 * 风险决策模型调用证据服务实现。
 */
@RequiredArgsConstructor
@Service
public class RiskDecisionModelServiceImpl extends ServiceImpl<RiskDecisionModelMapper, RiskDecisionModel>
    implements IRiskDecisionModelService {

    private final RiskDecisionModelMapper decisionModelMapper;

    @Override
    public RiskDecisionModelVo queryById(Long decisionModelId) {
        return decisionModelMapper.selectVoById(decisionModelId);
    }

    @Override
    public PageResult<RiskDecisionModelVo> queryPageList(RiskDecisionModelBo bo, PageQuery pageQuery) {
        Page<RiskDecisionModelVo> result = decisionModelMapper.selectVoPage(pageQuery.build(), buildQueryWrapper(bo));
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    @Override
    public List<RiskDecisionModelVo> queryList(RiskDecisionModelBo bo) {
        return decisionModelMapper.selectVoList(buildQueryWrapper(bo));
    }

    private LambdaQueryWrapper<RiskDecisionModel> buildQueryWrapper(RiskDecisionModelBo bo) {
        return QueryBuilder.lambda(RiskDecisionModel.class)
            .eqIfPresent(RiskDecisionModel::getDecisionId, bo.getDecisionId())
            .eqIfText(RiskDecisionModel::getModelCode, bo.getModelCode())
            .eqIfText(RiskDecisionModel::getModelVersion, bo.getModelVersion())
            .eqIfText(RiskDecisionModel::getModelStatus, bo.getModelStatus())
            .orderByDesc(RiskDecisionModel::getDecisionModelId)
            .build();
    }

    @Override
    public Boolean insertByBo(RiskDecisionModelBo bo) {
        RiskDecisionModel add = MapstructUtils.convert(bo, RiskDecisionModel.class);
        validEntityBeforeSave(add);
        boolean saved = decisionModelMapper.insert(add) > 0;
        if (saved) {
            bo.setDecisionModelId(add.getDecisionModelId());
        }
        return saved;
    }

    @Override
    public Boolean updateByBo(RiskDecisionModelBo bo) {
        throw new ServiceException("模型调用证据仅允许追加，不可修改");
    }

    private void validEntityBeforeSave(RiskDecisionModel entity) {
        if (entity == null || entity.getDecisionId() == null || entity.getAttemptNo() == null
            || entity.getCallSeq() == null || entity.getCallSeq() <= 0 || entity.getModelId() == null
            || entity.getModelVersionId() == null || StringUtils.isBlank(entity.getModelCode())
            || StringUtils.isBlank(entity.getModelVersion()) || StringUtils.isBlank(entity.getArtifactUri())
            || StringUtils.isBlank(entity.getEngineVersion())) {
            throw new ServiceException("模型调用的决策、顺序、模型版本、制品URI和引擎版本必须完整");
        }
        if (entity.getArtifactHash() == null || !entity.getArtifactHash().matches("(?i)[0-9a-f]{64}")
            || (StringUtils.isNotBlank(entity.getInputHash())
                && !entity.getInputHash().matches("(?i)[0-9a-f]{64}"))) {
            throw new ServiceException("模型调用制品或输入快照哈希必须为SHA-256");
        }
        if (!List.of("PENDING", "RUNNING", "SUCCESS", "FAIL", "TIMEOUT", "SKIP").contains(entity.getModelStatus())) {
            throw new ServiceException("模型调用状态不合法");
        }
        if (entity.getStartTime() == null || (entity.getCostTime() != null && entity.getCostTime() < 0)) {
            throw new ServiceException("模型调用开始时间及非负耗时必须完整");
        }
        if (!List.of("PENDING", "RUNNING").contains(entity.getModelStatus())
            && (entity.getCostTime() == null || entity.getEndTime() == null)) {
            throw new ServiceException("已结束模型调用必须保存结束时间和耗时");
        }
        if (StringUtils.isBlank(entity.getInputHash())
            || (StringUtils.isBlank(entity.getInputSummary()) && StringUtils.isBlank(entity.getInputUri()))) {
            throw new ServiceException("模型调用必须保存输入快照及SHA-256哈希");
        }
        if ("SUCCESS".equals(entity.getModelStatus()) && StringUtils.isBlank(entity.getOutputData())) {
            throw new ServiceException("成功模型调用必须保存输出证据");
        }
        if (("FAIL".equals(entity.getModelStatus()) || "TIMEOUT".equals(entity.getModelStatus()))
            && StringUtils.isBlank(entity.getErrorMsg())) {
            throw new ServiceException("失败或超时模型调用必须保存错误信息");
        }
    }

    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        throw new ServiceException("模型调用证据仅允许追加，不可删除");
    }
}

package com.folypay.risk.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.bo.RiskDecisionBo;
import com.folypay.risk.domain.vo.RiskDecisionVo;
import com.folypay.risk.enums.FinalFlag;
import com.folypay.risk.enums.ProcessStatus;
import com.folypay.risk.enums.RiskResult;
import com.folypay.risk.mapper.RiskDecisionMapper;
import com.folypay.risk.service.IRiskDecisionService;
import com.folypay.risk.service.DecisionSampleFlowService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 风险决策服务实现。
 */
@RequiredArgsConstructor
@Service
public class RiskDecisionServiceImpl extends ServiceImpl<RiskDecisionMapper, RiskDecision> implements IRiskDecisionService {

    private final RiskDecisionMapper decisionMapper;

    @Autowired(required = false)
    private DecisionSampleFlowService decisionSampleFlowService;

    @Override
    public RiskDecisionVo queryById(Long decisionId) {
        return decisionMapper.selectVoById(decisionId);
    }

    @Override
    public PageResult<RiskDecisionVo> queryPageList(RiskDecisionBo bo, PageQuery pageQuery) {
        Page<RiskDecisionVo> result = decisionMapper.selectVoPage(pageQuery.build(), buildQueryWrapper(bo));
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    @Override
    public List<RiskDecisionVo> queryList(RiskDecisionBo bo) {
        return decisionMapper.selectVoList(buildQueryWrapper(bo));
    }

    private LambdaQueryWrapper<RiskDecision> buildQueryWrapper(RiskDecisionBo bo) {
        Map<String, Object> params = bo.getParams();
        return QueryBuilder.lambda(RiskDecision.class)
            .eqIfPresent(RiskDecision::getDecisionId, bo.getDecisionId())
            .likeIfText(RiskDecision::getBizNo, bo.getBizNo())
            .eqIfText(RiskDecision::getSceneCode, bo.getSceneCode())
            .eqIfText(RiskDecision::getRequestId, bo.getRequestId())
            .eqIfText(RiskDecision::getBizType, bo.getBizType())
            .eqIfPresent(RiskDecision::getBizId, bo.getBizId())
            .eqIfPresent(RiskDecision::getCustomerId, bo.getCustomerId())
            .eqIfText(RiskDecision::getProcessStatus, bo.getProcessStatus())
            .eqIfText(RiskDecision::getRiskResult, bo.getRiskResult())
            .eqIfText(RiskDecision::getFinalFlag, bo.getFinalFlag())
            .eq(RiskDecision::getArchiveStatus, "ONLINE")
            .betweenParams(RiskDecision::getCreateTime, params, "beginTime", "endTime")
            .orderByDesc(RiskDecision::getDecisionId)
            .build();
    }

    @Override
    public Boolean insertByBo(RiskDecisionBo bo) {
        RiskDecision add = MapstructUtils.convert(bo, RiskDecision.class);
        validEntityBeforeSave(add);
        boolean saved = decisionMapper.insert(add) > 0;
        if (saved) {
            bo.setDecisionId(add.getDecisionId());
        }
        return saved;
    }

    @Override
    public Boolean updateByBo(RiskDecisionBo bo) {
        RiskDecision update = MapstructUtils.convert(bo, RiskDecision.class);
        validEntityBeforeSave(update);
        if (update.getDecisionId() == null) {
            throw new ServiceException("决策ID不能为空");
        }
        RiskDecision current = decisionMapper.selectById(update.getDecisionId());
        if (current == null) {
            return false;
        }
        assertNotFinal(current);
        return decisionMapper.updateById(update) > 0;
    }

    private void validEntityBeforeSave(RiskDecision entity) {
        if (entity == null) {
            throw new ServiceException("决策内容不能为空");
        }
        if (FinalFlag.Y.getCode().equals(entity.getFinalFlag())
            || RiskResult.PASS.getCode().equals(entity.getRiskResult())
            || RiskResult.REJECT.getCode().equals(entity.getRiskResult())) {
            throw new ServiceException("最终结论只能通过决策或人工复审状态机写入");
        }
    }

    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        if (ids == null || ids.isEmpty()) {
            return false;
        }
        List<RiskDecision> decisions = decisionMapper.selectByIds(ids);
        decisions.forEach(this::assertNotFinal);
        return decisionMapper.deleteByIds(ids) > 0;
    }

    private void assertNotFinal(RiskDecision decision) {
        if (FinalFlag.Y.getCode().equals(decision.getFinalFlag())) {
            throw new ServiceException("已最终决策不可修改或删除: " + decision.getDecisionId());
        }
    }

    @Override
    public RiskDecision queryByRequest(String sceneCode, String requestId) {
        return decisionMapper.selectOne(QueryBuilder.lambda(RiskDecision.class)
            .eq(RiskDecision::getSceneCode, sceneCode)
            .eq(RiskDecision::getRequestId, requestId)
            .build());
    }

    @Override
    public RiskDecision queryEntityById(Long decisionId) {
        return decisionMapper.selectById(decisionId);
    }

    @Override
    public RiskDecision queryLatestByOriginalDecisionId(Long originalDecisionId) {
        if (originalDecisionId == null) {
            return null;
        }
        List<RiskDecision> decisions = decisionMapper.selectList(QueryBuilder.lambda(RiskDecision.class)
            .eq(RiskDecision::getOriginalDecisionId, originalDecisionId)
            .eq(RiskDecision::getArchiveStatus, "ONLINE")
            .orderByDesc(RiskDecision::getDecisionId)
            .build());
        return decisions.isEmpty() ? null : decisions.getFirst();
    }

    @Override
    public Boolean insertDecision(RiskDecision decision) {
        return decisionMapper.insert(decision) > 0;
    }

    @Override
    public Boolean startAttempt(Long decisionId, LocalDateTime startTime, LocalDateTime recoverableBefore) {
        LambdaUpdateWrapper<RiskDecision> update = Wrappers.lambdaUpdate(RiskDecision.class)
            .eq(RiskDecision::getDecisionId, decisionId)
            .eq(RiskDecision::getFinalFlag, FinalFlag.N.getCode())
            .and(status -> status.in(RiskDecision::getProcessStatus,
                    ProcessStatus.PENDING.getCode(), ProcessStatus.FAIL.getCode(),
                    ProcessStatus.WAITING_DATA.getCode())
                .or(recovering -> recovering.eq(RiskDecision::getProcessStatus, ProcessStatus.PROCESSING.getCode())
                    .and(started -> started.lt(RiskDecision::getStartTime, recoverableBefore)
                        .or().isNull(RiskDecision::getStartTime))))
            .set(RiskDecision::getProcessStatus, ProcessStatus.PROCESSING.getCode())
            .set(RiskDecision::getRiskResult, "")
            .set(RiskDecision::getStartTime, startTime)
            .set(RiskDecision::getEndTime, null)
            .set(RiskDecision::getErrorCode, "")
            .set(RiskDecision::getErrorMsg, "")
            .setSql("attempt_no = attempt_no + 1");
        return decisionMapper.update(null, update) > 0;
    }

    @Override
    public Boolean completeAttempt(RiskDecision decision) {
        LambdaUpdateWrapper<RiskDecision> update = Wrappers.lambdaUpdate(RiskDecision.class)
            .eq(RiskDecision::getDecisionId, decision.getDecisionId())
            .eq(RiskDecision::getAttemptNo, decision.getAttemptNo())
            .eq(RiskDecision::getProcessStatus, ProcessStatus.PROCESSING.getCode())
            .eq(RiskDecision::getFinalFlag, FinalFlag.N.getCode())
            .set(RiskDecision::getProcessStatus, decision.getProcessStatus())
            .set(RiskDecision::getRiskResult, decision.getRiskResult())
            .set(RiskDecision::getFinalFlag, decision.getFinalFlag())
            .set(RiskDecision::getRiskScore, decision.getRiskScore())
            .set(RiskDecision::getFraudScore, decision.getFraudScore())
            .set(RiskDecision::getRiskLevel, decision.getRiskLevel())
            .set(RiskDecision::getReasonCodes, decision.getReasonCodes())
            .set(RiskDecision::getDecisionDomain, decision.getDecisionDomain())
            .set(RiskDecision::getSuggestAmount, decision.getSuggestAmount())
            .set(RiskDecision::getSuggestInterestRate, decision.getSuggestInterestRate())
            .set(RiskDecision::getSuggestTerm, decision.getSuggestTerm())
            .set(RiskDecision::getSuggestCatRate, decision.getSuggestCatRate())
            .set(RiskDecision::getSuggestDownPaymentRate, decision.getSuggestDownPaymentRate())
            .set(RiskDecision::getSuggestDownPaymentAmount, decision.getSuggestDownPaymentAmount())
            .set(RiskDecision::getEarliestDisburseTime, decision.getEarliestDisburseTime())
            .set(RiskDecision::getDispositionJson, decision.getDispositionJson())
            .set(RiskDecision::getLatencyBudgetMs, decision.getLatencyBudgetMs())
            .set(RiskDecision::getWaitReason, decision.getWaitReason())
            .set(RiskDecision::getStrategyId, decision.getStrategyId())
            .set(RiskDecision::getStrategyVersion, decision.getStrategyVersion())
            .set(RiskDecision::getReleaseId, decision.getReleaseId())
            .set(RiskDecision::getVariableSetId, decision.getVariableSetId())
            .set(RiskDecision::getVariableSetVersion, decision.getVariableSetVersion())
            .set(RiskDecision::getExecutionMode, decision.getExecutionMode())
            .set(RiskDecision::getOfflineDataVersion, decision.getOfflineDataVersion())
            .set(RiskDecision::getEngineVersion, decision.getEngineVersion())
            .set(RiskDecision::getRuleArtifactHash, decision.getRuleArtifactHash())
            .set(RiskDecision::getSnapshotUri, decision.getSnapshotUri())
            .set(RiskDecision::getSnapshotHash, decision.getSnapshotHash())
            .set(RiskDecision::getSensitiveLevel, decision.getSensitiveLevel())
            .set(RiskDecision::getDegradeCode, decision.getDegradeCode())
            .set(RiskDecision::getDegradeDetail, decision.getDegradeDetail())
            .set(RiskDecision::getEndTime, decision.getEndTime())
            .set(RiskDecision::getCostTime, decision.getCostTime());
        boolean updated = decisionMapper.update(null, update) > 0;
        if (updated && decisionSampleFlowService != null) {
            decisionSampleFlowService.generateFromDecision(decision);
        }
        return updated;
    }

    @Override
    public Boolean startManualReview(Long decisionId, Integer attemptNo) {
        LambdaUpdateWrapper<RiskDecision> update = Wrappers.lambdaUpdate(RiskDecision.class)
            .eq(RiskDecision::getDecisionId, decisionId)
            .eq(RiskDecision::getAttemptNo, attemptNo)
            .eq(RiskDecision::getProcessStatus, ProcessStatus.SUCCESS.getCode())
            .in(RiskDecision::getRiskResult, RiskResult.MANUAL.getCode(), RiskResult.SUPPLEMENT.getCode())
            .eq(RiskDecision::getFinalFlag, FinalFlag.N.getCode())
            .set(RiskDecision::getProcessStatus, ProcessStatus.PROCESSING.getCode());
        return decisionMapper.update(null, update) > 0;
    }

    @Override
    public Boolean requestSupplement(Long decisionId, Integer attemptNo) {
        LambdaUpdateWrapper<RiskDecision> update = Wrappers.lambdaUpdate(RiskDecision.class)
            .eq(RiskDecision::getDecisionId, decisionId)
            .eq(RiskDecision::getAttemptNo, attemptNo)
            .eq(RiskDecision::getProcessStatus, ProcessStatus.SUCCESS.getCode())
            .in(RiskDecision::getRiskResult, RiskResult.MANUAL.getCode(), RiskResult.SUPPLEMENT.getCode())
            .eq(RiskDecision::getFinalFlag, FinalFlag.N.getCode())
            .set(RiskDecision::getRiskResult, RiskResult.SUPPLEMENT.getCode());
        return decisionMapper.update(null, update) > 0;
    }

    @Override
    public Boolean failAttempt(Long decisionId, Integer attemptNo, String errorCode, String errorMessage, Long costTime) {
        LambdaUpdateWrapper<RiskDecision> update = Wrappers.lambdaUpdate(RiskDecision.class)
            .eq(RiskDecision::getDecisionId, decisionId)
            .eq(RiskDecision::getAttemptNo, attemptNo)
            .eq(RiskDecision::getProcessStatus, ProcessStatus.PROCESSING.getCode())
            .eq(RiskDecision::getFinalFlag, FinalFlag.N.getCode())
            .set(RiskDecision::getProcessStatus, ProcessStatus.FAIL.getCode())
            .set(RiskDecision::getRiskResult, "")
            .set(RiskDecision::getFinalFlag, FinalFlag.N.getCode())
            .set(RiskDecision::getErrorCode, StringUtils.substring(errorCode, 0, 64))
            .set(RiskDecision::getErrorMsg, StringUtils.substring(errorMessage, 0, 1000))
            .set(RiskDecision::getEndTime, LocalDateTime.now())
            .set(RiskDecision::getCostTime, costTime);
        return decisionMapper.update(null, update) > 0;
    }
}

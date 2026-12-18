package com.folypay.credit.service.impl;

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
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.core.RiskSuggestionValidator;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditContract;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.bo.CreditApplyBo;
import com.folypay.credit.domain.vo.CreditApplyVo;
import com.folypay.credit.enums.CreditContractStatusEnum;
import com.folypay.credit.enums.CreditLineStatusEnum;
import com.folypay.credit.enums.GrantBizStatusEnum;
import com.folypay.credit.enums.ProcessStatusEnum;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.credit.notify.MallNotifyService;
import com.folypay.credit.service.IApproveLogService;
import com.folypay.credit.service.ICreditApplyService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 授信申请 服务层实现。
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@RequiredArgsConstructor
@Service
public class CreditApplyServiceImpl extends ServiceImpl<CreditApplyMapper, CreditApply> implements ICreditApplyService {

    private final CreditApplyMapper applyMapper;
    private final CreditContractMapper contractMapper;
    private final CreditLineMapper lineMapper;
    private final CreditProductMapper productMapper;
    private final IApproveLogService approveLogService;
    private final RiskSuggestionValidator suggestionValidator;
    private final MallNotifyService mallNotifyService;

    @Override
    public PageResult<CreditApplyVo> selectPageApplyList(CreditApplyBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<CreditApply> lqw = buildQueryWrapper(bo);
        Page<CreditApplyVo> page = applyMapper.selectVoPage(pageQuery.build(), lqw);
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    @Override
    public CreditApplyVo selectApplyById(Long applyId) {
        return applyMapper.selectVoById(applyId);
    }

    private LambdaQueryWrapper<CreditApply> buildQueryWrapper(CreditApplyBo bo) {
        Map<String, Object> params = bo.getParams();
        return QueryBuilder.lambda(CreditApply.class)
            .eqIfText(CreditApply::getApplyNo, bo.getApplyNo())
            .eqIfPresent(CreditApply::getCustomerId, bo.getCustomerId())
            .eqIfPresent(CreditApply::getProductId, bo.getProductId())
            .eqIfText(CreditApply::getProcessStatus, bo.getProcessStatus())
            .eqIfText(CreditApply::getBizStatus, bo.getBizStatus())
            .betweenParams(CreditApply::getCreateTime, params, "beginTime", "endTime")
            .orderByAsc(CreditApply::getApplyId)
            .build();
    }

    @Override
    public void insertApply(CreditApplyBo bo) {
        CreditApply apply = MapstructUtils.convert(bo, CreditApply.class);
        apply.setApplyNo("CA" + IdWorker.getId());
        apply.setProcessStatus(ProcessStatusEnum.PENDING.getCode());
        apply.setBizStatus(GrantBizStatusEnum.APPLYING.getCode());
        applyMapper.insert(apply);
    }

    @Override
    public void updateApply(CreditApplyBo bo) {
        CreditApply apply = MapstructUtils.convert(bo, CreditApply.class);
        applyMapper.updateById(apply);
    }

    @Override
    public void deleteApplyByIds(List<Long> applyIds) {
        applyMapper.deleteByIds(applyIds);
    }

    /**
     * 人工授信生效必须基于同一最终风险通过结果，越界或越权调整进入异常审核。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approve(CreditApplyBo bo) {
        CreditApply apply = requiredApply(bo.getApplyId());
        if (StringUtils.notEquals(GrantBizStatusEnum.APPLYING.getCode(), apply.getBizStatus())) {
            throw new ServiceException("当前申请状态不允许审批,状态:" + apply.getBizStatus());
        }
        if (apply.getRiskDecisionId() == null
            || !"PASS".equals(apply.getRiskResult())
            || !"Y".equals(apply.getRiskFinalFlag())
            || !ProcessStatusEnum.SUCCESS.getCode().equals(apply.getRiskProcessStatus())) {
            throw new ServiceException("授信生效前必须取得最终风险通过结论");
        }
        if (StringUtils.isBlank(bo.getApprover())) {
            blockApproval(apply, null, "人工授信生效必须提供授权审批人", null);
            return;
        }
        RiskResult risk = storedRiskResult(apply);
        BigDecimal approveAmount = bo.getApproveAmount() != null ? bo.getApproveAmount() : apply.getRiskSuggestAmount();
        Integer approveTerm = bo.getApproveTerm() != null ? bo.getApproveTerm() : apply.getRiskSuggestTerm();
        BigDecimal approveRate = bo.getApproveRate() != null ? bo.getApproveRate() : apply.getRiskSuggestRate();
        if (isAdjusted(apply, approveAmount, approveTerm, approveRate) && StringUtils.isBlank(bo.getAdjustReason())) {
            blockApproval(apply, bo, "人工调整风险建议必须填写调整理由", null);
            return;
        }
        CreditProduct product = productMapper.selectById(apply.getProductId());
        String error = suggestionValidator.validate(apply, product, risk, approveAmount, approveTerm, approveRate, false);
        if (error != null) {
            blockApproval(apply, bo, error, null);
            return;
        }
        doApprove(apply, bo, risk, product, approveAmount, approveTerm, approveRate, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reject(CreditApplyBo bo) {
        CreditApply apply = requiredApply(bo.getApplyId());
        if (StringUtils.notEquals(GrantBizStatusEnum.APPLYING.getCode(), apply.getBizStatus())) {
            throw new ServiceException("当前申请状态不允许审批,状态:" + apply.getBizStatus());
        }
        apply.setApprover(bo.getApprover());
        apply.setApproveOpinion(bo.getApproveOpinion());
        apply.setApproveTime(LocalDateTime.now());
        apply.setProcessStatus(ProcessStatusEnum.SUCCESS.getCode());
        apply.setBizStatus(GrantBizStatusEnum.REJECTED.getCode());
        applyMapper.updateById(apply);
        approveLogService.recordRisk("CREDIT", apply.getApplyId(), apply.getApplyNo(), "GRANT_REJECT",
            bo.getApprover(), "REJECT", bo.getApproveOpinion(), apply.getRiskDecisionId());
        mallNotifyService.notifyCreditResult(apply, null, "REJECTED", bo.getApproveOpinion());
    }

    /**
     * 风险结果回写与信贷副作用位于同一本地事务，同一决策的重复回写直接返回。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void applyRiskResult(Long applyId, RiskResult result) {
        CreditApply apply = requiredApply(applyId);
        RiskResult actual = result != null ? result : RiskResult.technicalFailure(apply.getApplyNo(), "风险结果为空");
        assertDecisionMatches(apply, actual);
        if (Objects.equals(apply.getRiskDecisionId(), actual.getDecisionId())
            && (GrantBizStatusEnum.EFFECTIVE.getCode().equals(apply.getBizStatus())
            || GrantBizStatusEnum.REJECTED.getCode().equals(apply.getBizStatus()))) {
            return;
        }
        String summary = reasonSummary(actual);
        if (isDuplicate(apply, actual, summary)) {
            return;
        }
        fillRiskSummary(apply, actual, summary);
        if ("FAIL".equals(actual.getProcessStatus()) || "FAIL".equals(actual.getRiskResult())) {
            apply.setProcessStatus(ProcessStatusEnum.FAIL.getCode());
            apply.setBizStatus(GrantBizStatusEnum.APPLYING.getCode());
            applyMapper.updateById(apply);
            recordRisk(apply, "RISK", "RISK_FAIL", summary);
            return;
        }
        if (actual.getDecisionId() == null) {
            apply.setProcessStatus(ProcessStatusEnum.FAIL.getCode());
            apply.setBizStatus(GrantBizStatusEnum.APPLYING.getCode());
            apply.setRiskReasonSummary("风险响应缺少决策ID");
            applyMapper.updateById(apply);
            recordRisk(apply, "RISK", "RISK_FAIL", "风险响应缺少决策ID");
            return;
        }
        if ("REJECT".equals(actual.getRiskResult()) && Boolean.TRUE.equals(actual.getFinalFlag())
            && ProcessStatusEnum.SUCCESS.getCode().equals(actual.getProcessStatus())) {
            apply.setProcessStatus(ProcessStatusEnum.SUCCESS.getCode());
            apply.setBizStatus(GrantBizStatusEnum.REJECTED.getCode());
            apply.setApproveTime(LocalDateTime.now());
            apply.setApprover("risk-system");
            apply.setApproveOpinion(summary);
            applyMapper.updateById(apply);
            recordRisk(apply, "RISK", "REJECT", summary);
            mallNotifyService.notifyCreditResult(apply, null, "REJECTED", summary);
            return;
        }
        if ("PASS".equals(actual.getRiskResult()) && Boolean.TRUE.equals(actual.getFinalFlag())
            && ProcessStatusEnum.SUCCESS.getCode().equals(actual.getProcessStatus())) {
            routeFinalPass(apply, actual);
            return;
        }
        if ("MANUAL".equals(actual.getRiskResult()) || "SUPPLEMENT".equals(actual.getRiskResult())
            || !Boolean.TRUE.equals(actual.getFinalFlag())) {
            apply.setProcessStatus(ProcessStatusEnum.PROCESSING.getCode());
            apply.setBizStatus(GrantBizStatusEnum.APPLYING.getCode());
            applyMapper.updateById(apply);
            recordRisk(apply, "RISK", actual.getRiskResult(), summary);
            return;
        }
        apply.setProcessStatus(ProcessStatusEnum.FAIL.getCode());
        apply.setBizStatus(GrantBizStatusEnum.APPLYING.getCode());
        applyMapper.updateById(apply);
        recordRisk(apply, "RISK", "RISK_FAIL", "风险处理状态、结果与最终标记组合无效");
    }

    private void routeFinalPass(CreditApply apply, RiskResult risk) {
        CreditProduct product = productMapper.selectById(apply.getProductId());
        boolean automatic = product != null && "Y".equals(product.getRiskAutoGrant());
        if (!automatic) {
            apply.setProcessStatus(ProcessStatusEnum.PROCESSING.getCode());
            apply.setBizStatus(GrantBizStatusEnum.APPLYING.getCode());
            applyMapper.updateById(apply);
            recordRisk(apply, "RISK", "WAIT_MANUAL", "最终风险通过，等待授权人工授信生效");
            return;
        }
        CreditApplyBo bo = new CreditApplyBo();
        bo.setApplyId(apply.getApplyId());
        bo.setApprover("risk-system");
        bo.setApproveOpinion("产品授权自动授信生效");
        BigDecimal amount = risk.getSuggestAmount();
        Integer term = apply.getRiskSuggestTerm();
        BigDecimal rate = risk.getRate();
        String error = suggestionValidator.validate(apply, product, risk, amount, term, rate, true);
        if (error != null) {
            blockApproval(apply, bo, error, risk);
            return;
        }
        doApprove(apply, bo, risk, product, amount, term, rate, true);
    }

    private void doApprove(CreditApply apply, CreditApplyBo bo, RiskResult risk, CreditProduct product,
                           BigDecimal approveAmount, Integer approveTerm, BigDecimal approveRate, boolean automatic) {
        apply.setApproveAmount(approveAmount);
        apply.setApproveTerm(approveTerm);
        apply.setApproveRate(approveRate);
        apply.setApprover(bo.getApprover());
        apply.setApproveOpinion(bo.getApproveOpinion());
        apply.setApproveTime(LocalDateTime.now());
        apply.setProcessStatus(ProcessStatusEnum.SUCCESS.getCode());
        apply.setBizStatus(GrantBizStatusEnum.EFFECTIVE.getCode());
        applyMapper.updateById(apply);

        CreditContract contract = new CreditContract();
        contract.setContractNo("CC" + IdWorker.getId());
        contract.setApplyId(apply.getApplyId());
        contract.setCustomerId(apply.getCustomerId());
        contract.setProductId(apply.getProductId());
        contract.setContractAmount(approveAmount);
        contract.setCurrency(apply.getCurrency());
        contract.setInterestRate(approveRate);
        contract.setCatRate(product.getCatRate());
        contract.setSignDate(LocalDateTime.now());
        contract.setEffectiveDate(LocalDateTime.now());
        contract.setExpireDate(apply.getExpireDate());
        contract.setPartnerReqNo(apply.getPartnerReqNo());
        contract.setProcessStatus("SIGNED");
        contract.setBizStatus(CreditContractStatusEnum.EFFECTIVE.getCode());
        contractMapper.insert(contract);

        CreditLine line = new CreditLine();
        line.setCreditContractId(contract.getContractId());
        line.setCustomerId(apply.getCustomerId());
        line.setProductId(apply.getProductId());
        line.setTotalAmount(approveAmount);
        line.setUsedAmount(BigDecimal.ZERO);
        line.setAvailableAmount(approveAmount);
        line.setFrozenAmount(BigDecimal.ZERO);
        line.setCurrency(apply.getCurrency());
        line.setEffectiveDate(LocalDateTime.now());
        line.setExpireDate(apply.getExpireDate());
        line.setBizStatus(CreditLineStatusEnum.NORMAL.getCode());
        lineMapper.insert(line);

        String opinion = "建议额度=" + risk.getSuggestAmount() + ",批准额度=" + approveAmount
            + ",建议利率=" + risk.getRate() + ",批准利率=" + approveRate
            + ",自动生效=" + automatic + ",调整理由=" + StringUtils.blankToDefault(bo.getAdjustReason(), "无")
            + ",审批意见=" + StringUtils.blankToDefault(bo.getApproveOpinion(), "无");
        recordRisk(apply, automatic ? "RISK_AUTO_GRANT" : "MANUAL_GRANT", "APPROVE", opinion);
        mallNotifyService.notifyCreditResult(apply, contract.getContractNo(), "APPROVED", null);
    }

    private void blockApproval(CreditApply apply, CreditApplyBo bo, String error, RiskResult risk) {
        apply.setProcessStatus(ProcessStatusEnum.FAIL.getCode());
        apply.setBizStatus(GrantBizStatusEnum.APPLYING.getCode());
        apply.setApproveOpinion(error);
        if (bo != null) {
            apply.setApprover(bo.getApprover());
        }
        applyMapper.updateById(apply);
        recordRisk(apply, "PRODUCT_CONSTRAINT", "CONSTRAINT_REJECT", error);
    }

    private CreditApply requiredApply(Long applyId) {
        CreditApply apply = applyMapper.selectById(applyId);
        if (apply == null) {
            throw new ServiceException("授信申请不存在");
        }
        return apply;
    }

    private void assertDecisionMatches(CreditApply apply, RiskResult result) {
        if (apply.getRiskDecisionId() != null && result.getDecisionId() != null
            && !Objects.equals(apply.getRiskDecisionId(), result.getDecisionId())) {
            throw new ServiceException("风险决策与授信申请已有决策关联不一致");
        }
    }

    private boolean isDuplicate(CreditApply apply, RiskResult result, String summary) {
        return apply.getRiskProcessStatus() != null
            && Objects.equals(apply.getRiskDecisionId(), result.getDecisionId())
            && Objects.equals(apply.getRiskProcessStatus(), result.getProcessStatus())
            && Objects.equals(apply.getRiskResult(), result.getRiskResult())
            && Objects.equals(apply.getRiskFinalFlag(), Boolean.TRUE.equals(result.getFinalFlag()) ? "Y" : "N")
            && Objects.equals(apply.getRiskReasonSummary(), summary);
    }

    private void fillRiskSummary(CreditApply apply, RiskResult result, String summary) {
        apply.setRiskDecisionId(result.getDecisionId());
        apply.setRiskScore(result.getScore() == null ? null :
            result.getScore().setScale(0, RoundingMode.HALF_UP).intValue());
        apply.setRiskResult(result.getRiskResult());
        apply.setRiskProcessStatus(result.getProcessStatus());
        apply.setRiskFinalFlag(Boolean.TRUE.equals(result.getFinalFlag()) ? "Y" : "N");
        apply.setRiskReasonSummary(summary);
        apply.setRiskSuggestAmount(result.getSuggestAmount());
        apply.setRiskSuggestRate(result.getRate());
        if (result.getSuggestAmount() != null) {
            apply.setRiskSuggestTerm(apply.getApplyTerm());
        }
    }

    private RiskResult storedRiskResult(CreditApply apply) {
        RiskResult risk = new RiskResult();
        risk.setDecisionId(apply.getRiskDecisionId());
        risk.setRequestId(apply.getApplyNo());
        risk.setProcessStatus(apply.getRiskProcessStatus());
        risk.setRiskResult(apply.getRiskResult());
        risk.setFinalFlag("Y".equals(apply.getRiskFinalFlag()));
        risk.setSuggestAmount(apply.getRiskSuggestAmount());
        risk.setRate(apply.getRiskSuggestRate());
        return risk;
    }

    private String reasonSummary(RiskResult result) {
        String value = result.getReasons() == null || result.getReasons().isEmpty()
            ? result.getDegrade() : String.join(",", result.getReasons());
        if (StringUtils.isBlank(value)) {
            value = "无";
        }
        return value.substring(0, Math.min(value.length(), 1000));
    }

    private boolean isAdjusted(CreditApply apply, BigDecimal amount, Integer term, BigDecimal rate) {
        return different(amount, apply.getRiskSuggestAmount())
            || !Objects.equals(term, apply.getRiskSuggestTerm())
            || different(rate, apply.getRiskSuggestRate());
    }

    private boolean different(BigDecimal left, BigDecimal right) {
        return left == null ? right != null : right == null || left.compareTo(right) != 0;
    }

    private void recordRisk(CreditApply apply, String node, String action, String opinion) {
        approveLogService.recordRisk("CREDIT", apply.getApplyId(), apply.getApplyNo(), node,
            StringUtils.blankToDefault(apply.getApprover(), "risk-system"), action, opinion,
            apply.getRiskDecisionId());
    }
}

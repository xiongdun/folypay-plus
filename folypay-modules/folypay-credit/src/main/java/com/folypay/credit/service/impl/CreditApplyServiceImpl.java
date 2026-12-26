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
import com.folypay.credit.api.domain.RemoteCreditActionVo;
import com.folypay.credit.api.domain.RemoteCreditCancelBo;
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.core.RiskSuggestionResolution;
import com.folypay.credit.core.RiskSuggestionValidator;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditContract;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.CreditProductRiskConfig;
import com.folypay.credit.domain.bo.CreditApplyBo;
import com.folypay.credit.domain.vo.CreditApplyVo;
import com.folypay.credit.enums.CreditContractStatusEnum;
import com.folypay.credit.enums.CreditLineStatusEnum;
import com.folypay.credit.enums.GrantBizStatusEnum;
import com.folypay.credit.enums.ProcessStatusEnum;
import com.folypay.credit.liteflow.CreditFlowChainExecutor;
import com.folypay.credit.liteflow.CreditFlowContext;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.mapper.CreditCustomerFinanceMapper;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.credit.notify.MallNotifyService;
import com.folypay.credit.service.IApproveLogService;
import com.folypay.credit.service.IBizStatusLogService;
import com.folypay.credit.service.CreditProductRiskConfigService;
import com.folypay.credit.service.ICreditApplyService;
import com.folypay.credit.service.IVersionedCreditGrantService;
import com.folypay.credit.service.ILoanContractService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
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
    private final ILoanContractService loanContractService;
    private final CreditFlowChainExecutor flowChainExecutor;
    private final IBizStatusLogService bizStatusLogService;

    // 版本化授信链路经进件、风险决策反向依赖当前服务，延迟注入以打破启动时的循环依赖
    @Lazy
    @Autowired(required = false)
    private IVersionedCreditGrantService versionedCreditGrantService;

    @Autowired(required = false)
    private CreditProductRiskConfigService productRiskConfigService;

    @Autowired(required = false)
    private CreditCustomerFinanceMapper financeMapper;

    private static final String CANCEL_ACTION_TYPE = "CANCEL_INSTALLMENT_CREDIT";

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
        CreditFlowContext context = new CreditFlowContext();
        context.setBizType("CREDIT");
        context.setBizId(apply.getApplyId());
        context.setBizNo(apply.getApplyNo());
        context.setCreditApply(apply);
        flowChainExecutor.execute(CreditFlowChainExecutor.CREDIT_CHAIN, context);
        bizStatusLogService.recordTransition("CREDIT", apply.getApplyId(), apply.getApplyNo(),
            null, apply.getProcessStatus(), null, apply.getBizStatus(),
            "CREDIT_INTAKE", bo.getApprover(), null, bo.getPartnerReqNo());
    }

    @Override
    public void updateApply(CreditApplyBo bo) {
        throw new ServiceException("管理端已禁用通用授信编辑，请使用授信审批/人工推翻复核专用命令");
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
        if (versionedCreditGrantService != null && versionedCreditGrantService.handles(apply.getApplyId())) {
            throw new ServiceException("版本化授信必须由客户接受方案并签署后生效，不能走旧人工授信生效");
        }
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
        String fromProcess = apply.getProcessStatus();
        String fromBiz = apply.getBizStatus();
        apply.setApprover(bo.getApprover());
        apply.setApproveOpinion(bo.getApproveOpinion());
        apply.setApproveTime(LocalDateTime.now());
        apply.setProcessStatus(ProcessStatusEnum.SUCCESS.getCode());
        apply.setBizStatus(GrantBizStatusEnum.REJECTED.getCode());
        updateApply(apply, fromProcess, fromBiz, "MANUAL_REJECT", bo.getApprover(), null);
        approveLogService.recordRisk("CREDIT", apply.getApplyId(), apply.getApplyNo(), "GRANT_REJECT",
            bo.getApprover(), "REJECT", bo.getApproveOpinion(), apply.getRiskDecisionId());
        mallNotifyService.notifyCreditResult(apply, null, "REJECTED", bo.getApproveOpinion());
    }

    /**
     * 取消事实、合同终止和额度销户在同一本地事务中完成，重复请求仅返回首次事实。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public RemoteCreditActionVo cancelInstallmentCredit(RemoteCreditCancelBo request) {
        if (request == null || StringUtils.isBlank(request.getMallOrderNo()) || StringUtils.isBlank(request.getRequestId())) {
            throw new ServiceException("商城订单号与取消请求号不能为空");
        }
        CreditApply apply = applyMapper.lambda()
            .eq(CreditApply::getMallOrderNo, request.getMallOrderNo()).one();
        if (apply == null) {
            return cancelReceipt(request.getRequestId(), "授信申请不存在，无需取消", LocalDateTime.now());
        }
        if (versionedCreditGrantService != null && versionedCreditGrantService.handles(apply.getApplyId())) {
            return versionedCreditGrantService.cancelGrant(apply, request);
        }
        if (StringUtils.isNotBlank(apply.getCancelRequestId())) {
            if (StringUtils.notEquals(request.getRequestId(), apply.getCancelRequestId())) {
                throw new ServiceException("同一商城订单的取消请求号不一致");
            }
            return cancelReceipt(apply.getCancelRequestId(), apply.getCancelReason(), apply.getCancelTime());
        }

        CreditContract contract = null;
        CreditLine line = null;
        if (GrantBizStatusEnum.EFFECTIVE.getCode().equals(apply.getBizStatus())) {
            contract = contractMapper.lambda().eq(CreditContract::getApplyId, apply.getApplyId()).one();
            if (contract == null) {
                throw new ServiceException("已生效授信的合同不存在");
            }
            line = lineMapper.lambda().eq(CreditLine::getCreditContractId, contract.getContractId()).one();
            if (line == null) {
                throw new ServiceException("已生效授信的额度账户不存在");
            }
            if (line.getUsedAmount() != null && line.getUsedAmount().compareTo(BigDecimal.ZERO) > 0) {
                throw new ServiceException("授信额度已占用，不允许普通取消");
            }
            if (!loanContractService.selectByCreditContractId(contract.getContractId()).isEmpty()) {
                throw new ServiceException("授信已存在借据，不允许普通取消");
            }
        } else if (!GrantBizStatusEnum.APPLYING.getCode().equals(apply.getBizStatus())
            && !GrantBizStatusEnum.REJECTED.getCode().equals(apply.getBizStatus())) {
            throw new ServiceException("当前申请状态不允许取消,状态:" + apply.getBizStatus());
        }

        String fromProcess = apply.getProcessStatus();
        String fromBiz = apply.getBizStatus();
        LocalDateTime cancelTime = LocalDateTime.now();
        apply.setCancelRequestId(request.getRequestId());
        apply.setCancelTime(cancelTime);
        apply.setCancelReason(request.getReason());
        apply.setProcessStatus(ProcessStatusEnum.CANCELED.getCode());
        apply.setBizStatus(GrantBizStatusEnum.INVALID.getCode());
        updateApply(apply, fromProcess, fromBiz, "CANCEL_INSTALLMENT_CREDIT", "system", request.getRequestId());
        if (contract != null) {
            String contractFrom = contract.getBizStatus();
            contract.setBizStatus(CreditContractStatusEnum.TERMINATED.getCode());
            contractMapper.updateById(contract);
            bizStatusLogService.recordTransition("CREDIT_CONTRACT", contract.getContractId(), contract.getContractNo(),
                contract.getProcessStatus(), contract.getProcessStatus(), contractFrom, contract.getBizStatus(),
                "CANCEL_INSTALLMENT_CREDIT", "system", apply.getRiskDecisionId(), request.getRequestId());
            String lineFrom = line.getBizStatus();
            line.setBizStatus(CreditLineStatusEnum.CLOSED.getCode());
            lineMapper.updateById(line);
            bizStatusLogService.recordTransition("CREDIT_LINE", line.getLineId(), contract.getContractNo(),
                null, null, lineFrom, line.getBizStatus(),
                "CANCEL_INSTALLMENT_CREDIT", "system", apply.getRiskDecisionId(), request.getRequestId());
        }
        approveLogService.recordRisk("CREDIT", apply.getApplyId(), apply.getApplyNo(), "CREDIT_CANCEL",
            "system", "CANCEL", "取消请求号=" + request.getRequestId()
                + ",原因=" + StringUtils.blankToDefault(request.getReason(), "无"), apply.getRiskDecisionId());
        return cancelReceipt(apply.getCancelRequestId(), apply.getCancelReason(), cancelTime);
    }

    private RemoteCreditActionVo cancelReceipt(String requestId, String reason, LocalDateTime cancelTime) {
        RemoteCreditActionVo receipt = new RemoteCreditActionVo();
        receipt.setActionRequestId(requestId);
        receipt.setActionType(CANCEL_ACTION_TYPE);
        receipt.setStatus("SUCCESS");
        receipt.setReason(reason);
        receipt.setFinishedTime(cancelTime);
        return receipt;
    }

    /**
     * 风险结果回写与信贷副作用位于同一本地事务，同一决策的重复回写直接返回。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void applyRiskResult(Long applyId, RiskResult result) {
        CreditApply apply = requiredApply(applyId);
        if (versionedCreditGrantService != null && versionedCreditGrantService.handles(applyId)) {
            versionedCreditGrantService.applyRiskResult(applyId, result);
            return;
        }
        if (ProcessStatusEnum.CANCELED.getCode().equals(apply.getProcessStatus())
            || GrantBizStatusEnum.INVALID.getCode().equals(apply.getBizStatus())) {
            return;
        }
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
        String fromProcess = apply.getProcessStatus();
        String fromBiz = apply.getBizStatus();
        fillRiskSummary(apply, actual, summary);
        if ("FAIL".equals(actual.getProcessStatus()) || "FAIL".equals(actual.getRiskResult())) {
            apply.setProcessStatus(ProcessStatusEnum.FAIL.getCode());
            apply.setBizStatus(GrantBizStatusEnum.APPLYING.getCode());
            updateApply(apply, fromProcess, fromBiz, "RISK_TECHNICAL_FAILURE", "risk-system", actual.getEventId());
            recordRisk(apply, "RISK", "RISK_FAIL", summary);
            return;
        }
        if (actual.getDecisionId() == null) {
            apply.setProcessStatus(ProcessStatusEnum.FAIL.getCode());
            apply.setBizStatus(GrantBizStatusEnum.APPLYING.getCode());
            apply.setRiskReasonSummary("风险响应缺少决策ID");
            updateApply(apply, fromProcess, fromBiz, "RISK_INVALID_RESPONSE", "risk-system", actual.getEventId());
            recordRisk(apply, "RISK", "RISK_FAIL", "风险响应缺少决策ID");
            return;
        }
        if ("REJECT".equals(actual.getRiskResult()) && Boolean.TRUE.equals(actual.getFinalFlag())
            && ProcessStatusEnum.SUCCESS.getCode().equals(actual.getProcessStatus())) {
            apply.setProcessStatus(ProcessStatusEnum.SUCCESS.getCode());
            apply.setBizStatus(GrantBizStatusEnum.REJECTED.getCode());
            apply.setApproveTime(LocalDateTime.now());
            apply.setApprover("risk-system");
            apply.setApproveOpinion(StringUtils.substring(summary, 0, 500));
            updateApply(apply, fromProcess, fromBiz, "RISK_FINAL_REJECT", "risk-system", actual.getEventId());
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
            updateApply(apply, fromProcess, fromBiz, "RISK_INTERMEDIATE", "risk-system", actual.getEventId());
            recordRisk(apply, "RISK", actual.getRiskResult(), summary);
            return;
        }
        apply.setProcessStatus(ProcessStatusEnum.FAIL.getCode());
        apply.setBizStatus(GrantBizStatusEnum.APPLYING.getCode());
        updateApply(apply, fromProcess, fromBiz, "RISK_INVALID_RESPONSE", "risk-system", actual.getEventId());
        recordRisk(apply, "RISK", "RISK_FAIL", "风险处理状态、结果与最终标记组合无效");
    }

    private void routeFinalPass(CreditApply apply, RiskResult risk) {
        CreditProduct product = productMapper.selectById(apply.getProductId());
        CreditProductRiskConfig config = productRiskConfigService == null ? null
            : productRiskConfigService.resolveActive(apply.getProductId(), LocalDateTime.now());
        if (config != null) {
            routeConfiguredPass(apply, risk, product, config);
            return;
        }
        boolean automatic = product != null && "Y".equals(product.getRiskAutoGrant());
        if (!automatic) {
            String fromProcess = apply.getProcessStatus();
            String fromBiz = apply.getBizStatus();
            apply.setProcessStatus(ProcessStatusEnum.PROCESSING.getCode());
            apply.setBizStatus(GrantBizStatusEnum.APPLYING.getCode());
            updateApply(apply, fromProcess, fromBiz, "RISK_WAIT_MANUAL", "risk-system", risk.getEventId());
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

private void routeConfiguredPass(CreditApply apply, RiskResult risk, CreditProduct product,
                                     CreditProductRiskConfig config) {
        CreditApplyBo bo = new CreditApplyBo();
        bo.setApplyId(apply.getApplyId());
        bo.setApprover("risk-system");
        bo.setApproveOpinion("产品风险配置授权自动授信生效");
        BigDecimal income = financeMapper == null ? null : financeMapper.sumMonthlyIncome(apply.getApplyId());
        RiskSuggestionResolution resolution = suggestionValidator.resolve(apply, product, config, risk, true, income);
        if (!resolution.passed()) {
            blockApproval(apply, bo, resolution.getError(), risk);
            return;
        }
        doApprove(apply, bo, risk, product, resolution.getFinalAmount(), resolution.getFinalTerm(),
            resolution.getFinalRate(), true, resolution);
    }

    private void doApprove(CreditApply apply, CreditApplyBo bo, RiskResult risk, CreditProduct product,
                           BigDecimal approveAmount, Integer approveTerm, BigDecimal approveRate, boolean automatic) {
        doApprove(apply, bo, risk, product, approveAmount, approveTerm, approveRate, automatic, null);
    }

    private void doApprove(CreditApply apply, CreditApplyBo bo, RiskResult risk, CreditProduct product,
                           BigDecimal approveAmount, Integer approveTerm, BigDecimal approveRate, boolean automatic,
                           RiskSuggestionResolution resolution) {
        String fromProcess = apply.getProcessStatus();
        String fromBiz = apply.getBizStatus();
        apply.setApproveAmount(approveAmount);
        apply.setApproveTerm(approveTerm);
        apply.setApproveRate(approveRate);
        apply.setApprover(bo.getApprover());
        apply.setApproveOpinion(bo.getApproveOpinion());
        apply.setApproveTime(LocalDateTime.now());
        apply.setProcessStatus(ProcessStatusEnum.SUCCESS.getCode());
        apply.setBizStatus(GrantBizStatusEnum.EFFECTIVE.getCode());
        updateApply(apply, fromProcess, fromBiz, automatic ? "RISK_AUTO_GRANT" : "MANUAL_GRANT",
            bo.getApprover(), risk.getEventId());

        CreditContract contract = new CreditContract();
        contract.setContractNo("CC" + IdWorker.getId());
        contract.setApplyId(apply.getApplyId());
        contract.setCustomerId(apply.getCustomerId());
        contract.setProductId(apply.getProductId());
        contract.setContractAmount(approveAmount);
        contract.setCurrency(apply.getCurrency());
        contract.setInterestRate(approveRate);
        contract.setCatRate(resolution != null && resolution.getFinalCatRate() != null
            ? resolution.getFinalCatRate() : product.getCatRate());
        contract.setSignDate(LocalDateTime.now());
        contract.setEffectiveDate(LocalDateTime.now());
        contract.setExpireDate(apply.getExpireDate());
        contract.setPartnerReqNo(apply.getPartnerReqNo());
        contract.setProcessStatus("SIGNED");
        contract.setBizStatus(CreditContractStatusEnum.EFFECTIVE.getCode());
        contractMapper.insert(contract);
        bizStatusLogService.recordTransition("CREDIT_CONTRACT", contract.getContractId(), contract.getContractNo(),
            null, contract.getProcessStatus(), null, contract.getBizStatus(),
            automatic ? "RISK_AUTO_GRANT" : "MANUAL_GRANT", bo.getApprover(), apply.getRiskDecisionId(), risk.getEventId());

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
        bizStatusLogService.recordTransition("CREDIT_LINE", line.getLineId(), contract.getContractNo(),
            null, null, null, line.getBizStatus(), automatic ? "RISK_AUTO_GRANT" : "MANUAL_GRANT",
            bo.getApprover(), apply.getRiskDecisionId(), risk.getEventId());

        String opinion = "建议额度=" + risk.getSuggestAmount() + ",批准额度=" + approveAmount
            + ",建议利率=" + risk.getRate() + ",批准利率=" + approveRate
            + ",自动生效=" + automatic + ",调整理由=" + StringUtils.blankToDefault(bo.getAdjustReason(), "无")
            + ",审批意见=" + StringUtils.blankToDefault(bo.getApproveOpinion(), "无");
        recordRisk(apply, automatic ? "RISK_AUTO_GRANT" : "MANUAL_GRANT", "APPROVE", opinion);
        mallNotifyService.notifyCreditResult(apply, contract.getContractNo(), "APPROVED", null);
    }

    private void blockApproval(CreditApply apply, CreditApplyBo bo, String error, RiskResult risk) {
        String fromProcess = apply.getProcessStatus();
        String fromBiz = apply.getBizStatus();
        apply.setProcessStatus(ProcessStatusEnum.FAIL.getCode());
        apply.setBizStatus(GrantBizStatusEnum.APPLYING.getCode());
        apply.setApproveOpinion(StringUtils.substring(error, 0, 500));
        if (bo != null) {
            apply.setApprover(bo.getApprover());
        }
        updateApply(apply, fromProcess, fromBiz, "PRODUCT_CONSTRAINT_REJECT",
            bo != null ? bo.getApprover() : "risk-system", risk != null ? risk.getEventId() : null);
        recordRisk(apply, "PRODUCT_CONSTRAINT", "CONSTRAINT_REJECT", error);
    }

    private void updateApply(CreditApply apply, String fromProcess, String fromBiz,
                             String action, String operator, String eventId) {
        applyMapper.updateById(apply);
        bizStatusLogService.recordTransition("CREDIT", apply.getApplyId(), apply.getApplyNo(),
            fromProcess, apply.getProcessStatus(), fromBiz, apply.getBizStatus(),
            action, eventId != null && eventId.startsWith("RECONCILE:") ? "snail-job" : operator,
            apply.getRiskDecisionId(), eventId);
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

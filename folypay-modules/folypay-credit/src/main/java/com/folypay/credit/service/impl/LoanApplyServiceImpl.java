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
import com.folypay.credit.api.domain.RemoteLoanApplyBo;
import com.folypay.credit.api.domain.RemoteLoanApplyVo;
import com.folypay.credit.core.CreditRiskEventFactory;
import com.folypay.credit.core.RepayPlanEngine;
import com.folypay.credit.core.RepayPlanResult;
import com.folypay.credit.core.RiskDecisionRequestFactory;
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.core.RiskService;
import com.folypay.credit.domain.CreditContract;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.LoanApply;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.bo.LoanApplyBo;
import com.folypay.credit.domain.vo.LoanApplyVo;
import com.folypay.credit.enums.CreditContractStatusEnum;
import com.folypay.credit.enums.CreditLineStatusEnum;
import com.folypay.credit.enums.LoanBizStatusEnum;
import com.folypay.credit.enums.LoanContractStatusEnum;
import com.folypay.credit.enums.ProcessStatusEnum;
import com.folypay.credit.enums.ProductStatusEnum;
import com.folypay.credit.liteflow.CreditFlowChainExecutor;
import com.folypay.credit.liteflow.CreditFlowContext;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.credit.mapper.LoanApplyMapper;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.mapper.RepayScheduleMapper;
import com.folypay.credit.notify.MallNotifyService;
import com.folypay.credit.service.IApproveLogService;
import com.folypay.credit.service.IBizStatusLogService;
import com.folypay.credit.service.ICreditLineService;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.credit.service.ILoanApplyService;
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
 * 用信申请 服务层实现。
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@RequiredArgsConstructor
@Service
public class LoanApplyServiceImpl extends ServiceImpl<LoanApplyMapper, LoanApply> implements ILoanApplyService {

    private final LoanApplyMapper applyMapper;
    private final LoanContractMapper loanContractMapper;
    private final RepayScheduleMapper scheduleMapper;
    private final CreditProductMapper productMapper;
    private final ICreditLineService lineService;
    private final RepayPlanEngine repayPlanEngine;
    private final RiskService riskService;
    private final RiskDecisionRequestFactory requestFactory;
    private final CreditLineMapper lineMapper;
    private final CreditContractMapper creditContractMapper;
    private final IApproveLogService approveLogService;
    private final ICreditOutboxEventService outboxEventService;
    private final MallNotifyService mallNotifyService;
    private final CreditFlowChainExecutor flowChainExecutor;
    private final IBizStatusLogService bizStatusLogService;

    @Override
    public PageResult<LoanApplyVo> selectPageApplyList(LoanApplyBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<LoanApply> lqw = buildQueryWrapper(bo);
        Page<LoanApplyVo> page = applyMapper.selectVoPage(pageQuery.build(), lqw);
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    @Override
    public LoanApplyVo selectApplyById(Long loanApplyId) {
        return applyMapper.selectVoById(loanApplyId);
    }

    private LambdaQueryWrapper<LoanApply> buildQueryWrapper(LoanApplyBo bo) {
        Map<String, Object> params = bo.getParams();
        return QueryBuilder.lambda(LoanApply.class)
            .eqIfText(LoanApply::getApplyNo, bo.getApplyNo())
            .eqIfPresent(LoanApply::getCustomerId, bo.getCustomerId())
            .eqIfPresent(LoanApply::getCreditContractId, bo.getCreditContractId())
            .eqIfText(LoanApply::getProcessStatus, bo.getProcessStatus())
            .eqIfText(LoanApply::getBizStatus, bo.getBizStatus())
            .betweenParams(LoanApply::getCreateTime, params, "beginTime", "endTime")
            .orderByAsc(LoanApply::getLoanApplyId)
            .build();
    }

    @Override
    public void insertApply(LoanApplyBo bo) {
        LoanApply apply = MapstructUtils.convert(bo, LoanApply.class);
        apply.setApplyNo("LA" + IdWorker.getId());
        apply.setProcessStatus(ProcessStatusEnum.PENDING.getCode());
        apply.setBizStatus(LoanBizStatusEnum.APPLYING.getCode());
        applyMapper.insert(apply);
        bizStatusLogService.recordTransition("LOAN", apply.getLoanApplyId(), apply.getApplyNo(),
            null, apply.getProcessStatus(), null, apply.getBizStatus(),
            "LOAN_INTAKE", bo.getApprover(), null, bo.getPartnerReqNo());
    }

    @Override
    public void updateApply(LoanApplyBo bo) {
        LoanApply before = requiredApply(bo.getLoanApplyId());
        LoanApply apply = MapstructUtils.convert(bo, LoanApply.class);
        applyMapper.updateById(apply);
        if (!Objects.equals(before.getProcessStatus(), apply.getProcessStatus())
            || !Objects.equals(before.getBizStatus(), apply.getBizStatus())) {
            bizStatusLogService.recordTransition("LOAN", apply.getLoanApplyId(), apply.getApplyNo(),
                before.getProcessStatus(), apply.getProcessStatus(), before.getBizStatus(), apply.getBizStatus(),
                "LOAN_UPDATE", bo.getApprover(), before.getRiskDecisionId(), null);
        }
    }

    @Override
    public void deleteApplyByIds(List<Long> loanApplyIds) {
        applyMapper.deleteByIds(loanApplyIds);
    }

    /**
     * 用信审批提交固定风险快照；已有决策关联时仅查询原结果，避免重新决策。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approve(LoanApplyBo bo) {
        LoanApply apply = requiredApply(bo.getLoanApplyId());
        if (LoanBizStatusEnum.TO_DISBURSE.getCode().equals(apply.getBizStatus())
            || LoanBizStatusEnum.DISBURSED.getCode().equals(apply.getBizStatus())) {
            return;
        }
        if (StringUtils.notEquals(LoanBizStatusEnum.APPLYING.getCode(), apply.getBizStatus())) {
            throw new ServiceException("当前申请状态不允许审批,状态:" + apply.getBizStatus());
        }
        CreditFlowContext flowContext = new CreditFlowContext();
        flowContext.setBizType("LOAN");
        flowContext.setBizId(apply.getLoanApplyId());
        flowContext.setBizNo(apply.getApplyNo());
        flowContext.setLoanApply(apply);
        flowContext.setCreditLine(lineMapper.selectById(apply.getLineId()));
        flowContext.setProduct(productMapper.selectById(apply.getProductId()));
        flowChainExecutor.execute(CreditFlowChainExecutor.LOAN_CHAIN, flowContext);
        RiskResult result;
        try {
            if (apply.getRiskDecisionId() != null || ProcessStatusEnum.FAIL.getCode().equals(apply.getProcessStatus())) {
                result = riskService.getDecision("LOAN", apply.getApplyNo());
            } else {
                result = riskService.evaluate(requestFactory.loanSnapshot(apply));
            }
        } catch (RuntimeException exception) {
            result = RiskResult.technicalFailure(apply.getApplyNo(), exception.getMessage());
        }
        routeRiskResult(apply, bo, result);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void applyRiskResult(Long loanApplyId, RiskResult result) {
        LoanApply apply = requiredApply(loanApplyId);
        LoanApplyBo bo = new LoanApplyBo();
        bo.setLoanApplyId(loanApplyId);
        bo.setApprover("risk-system");
        routeRiskResult(apply, bo, result);
        if (isMallApply(apply) && LoanBizStatusEnum.TO_DISBURSE.getCode().equals(apply.getBizStatus())) {
            disburse(loanApplyId);
        }
    }

    private boolean isMallApply(LoanApply apply) {
        return "MALL".equals(apply.getApplyChannel());
    }

    private void routeRiskResult(LoanApply apply, LoanApplyBo bo, RiskResult result) {
        RiskResult actual = result != null ? result : RiskResult.technicalFailure(apply.getApplyNo(), "风险结果尚未生成");
        assertDecisionMatches(apply, actual);
        if (Objects.equals(apply.getRiskDecisionId(), actual.getDecisionId())
            && (LoanBizStatusEnum.TO_DISBURSE.getCode().equals(apply.getBizStatus())
            || LoanBizStatusEnum.DISBURSED.getCode().equals(apply.getBizStatus())
            || LoanBizStatusEnum.REJECTED.getCode().equals(apply.getBizStatus()))) {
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
            apply.setBizStatus(LoanBizStatusEnum.APPLYING.getCode());
            updateApply(apply, fromProcess, fromBiz, "LOAN_RISK_TECHNICAL_FAILURE", "risk-system", actual.getEventId());
            recordRisk(apply, "LOAN_RISK", "RISK_FAIL", summary);
            return;
        }
        if (actual.getDecisionId() == null) {
            blockRiskRoute(apply, "风险响应缺少决策ID", actual.getEventId());
            return;
        }
        if ("REJECT".equals(actual.getRiskResult()) && Boolean.TRUE.equals(actual.getFinalFlag())
            && ProcessStatusEnum.SUCCESS.getCode().equals(actual.getProcessStatus())) {
            apply.setProcessStatus(ProcessStatusEnum.SUCCESS.getCode());
            apply.setBizStatus(LoanBizStatusEnum.REJECTED.getCode());
            apply.setApprover("risk-system");
            apply.setApproveTime(LocalDateTime.now());
            apply.setApproveOpinion(summary);
            updateApply(apply, fromProcess, fromBiz, "LOAN_RISK_FINAL_REJECT", "risk-system", actual.getEventId());
            recordRisk(apply, "LOAN_RISK", "REJECT", summary);
            if (isMallApply(apply)) {
                mallNotifyService.notifyLoanResult(apply, null, "REJECTED", summary);
            }
            return;
        }
        if ("PASS".equals(actual.getRiskResult()) && Boolean.TRUE.equals(actual.getFinalFlag())
            && ProcessStatusEnum.SUCCESS.getCode().equals(actual.getProcessStatus())) {
            String error = validateCurrentBusiness(apply);
            if (error != null) {
                blockRiskRoute(apply, error, actual.getEventId());
                return;
            }
            apply.setApprover(StringUtils.blankToDefault(bo.getApprover(), "risk-system"));
            apply.setApproveOpinion(bo.getApproveOpinion());
            apply.setApproveTime(LocalDateTime.now());
            apply.setProcessStatus(ProcessStatusEnum.SUCCESS.getCode());
            apply.setBizStatus(LoanBizStatusEnum.TO_DISBURSE.getCode());
            updateApply(apply, fromProcess, fromBiz, "LOAN_RISK_FINAL_PASS",
                StringUtils.blankToDefault(bo.getApprover(), "risk-system"), actual.getEventId());
            recordRisk(apply, "LOAN_RISK", "APPROVE", "最终风险通过，进入待放款");
            return;
        }
        if ("MANUAL".equals(actual.getRiskResult()) || "SUPPLEMENT".equals(actual.getRiskResult())
            || !Boolean.TRUE.equals(actual.getFinalFlag())) {
            apply.setProcessStatus(ProcessStatusEnum.PROCESSING.getCode());
            apply.setBizStatus(LoanBizStatusEnum.APPLYING.getCode());
            updateApply(apply, fromProcess, fromBiz, "LOAN_RISK_INTERMEDIATE", "risk-system", actual.getEventId());
            recordRisk(apply, "LOAN_RISK", actual.getRiskResult(), summary);
            return;
        }
        blockRiskRoute(apply, "风险处理状态、结果与最终标记组合无效", actual.getEventId());
    }

    /**
     * 放款前独立读取并校验最终风险、合同、额度、余额和客户关联，校验失败不占额。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void disburse(Long loanApplyId) {
        LoanApply apply = requiredApply(loanApplyId);
        if (LoanBizStatusEnum.DISBURSED.getCode().equals(apply.getBizStatus())) {
            return;
        }
        if (StringUtils.notEquals(LoanBizStatusEnum.TO_DISBURSE.getCode(), apply.getBizStatus())) {
            throw new ServiceException("当前状态不允许放款,状态:" + apply.getBizStatus());
        }
        String validationError = validateCurrentBusiness(apply);
        if (validationError != null) {
            approveLogService.recordIndependent("LOAN", apply.getLoanApplyId(), apply.getApplyNo(),
                "DISBURSE_PRECHECK", "system", "DISBURSE_BLOCK",
                "放款前状态变化或关联校验失败:" + validationError, apply.getRiskDecisionId());
            throw new ServiceException(validationError);
        }
        int claimed = applyMapper.update(null,
            com.baomidou.mybatisplus.core.toolkit.Wrappers.<LoanApply>lambdaUpdate()
                .set(LoanApply::getProcessStatus, ProcessStatusEnum.PROCESSING.getCode())
                .eq(LoanApply::getLoanApplyId, loanApplyId)
                .eq(LoanApply::getBizStatus, LoanBizStatusEnum.TO_DISBURSE.getCode()));
        if (claimed == 0) {
            LoanApply current = requiredApply(loanApplyId);
            if (LoanBizStatusEnum.DISBURSED.getCode().equals(current.getBizStatus())) {
                return;
            }
            throw new ServiceException("放款正在处理或状态已变化");
        }
        String fromProcess = apply.getProcessStatus();
        String fromBiz = apply.getBizStatus();
        apply.setProcessStatus(ProcessStatusEnum.PROCESSING.getCode());
        bizStatusLogService.recordTransition("LOAN", apply.getLoanApplyId(), apply.getApplyNo(),
            fromProcess, apply.getProcessStatus(), fromBiz, apply.getBizStatus(), "DISBURSE_START", "system",
            apply.getRiskDecisionId(), StringUtils.blankToDefault(apply.getLoanRequestId(), apply.getPartnerReqNo()));

        CreditProduct product = productMapper.selectById(apply.getProductId());
        LoanContract contract = new LoanContract();
        contract.setBillNo("LN" + IdWorker.getId());
        contract.setCreditContractId(apply.getCreditContractId());
        contract.setLoanApplyId(apply.getLoanApplyId());
        contract.setLineId(apply.getLineId());
        contract.setCustomerId(apply.getCustomerId());
        contract.setProductId(apply.getProductId());
        contract.setPrincipal(apply.getLoanAmount());
        contract.setCurrency(apply.getCurrency());
        contract.setInterestRate(apply.getInterestRate() != null ? apply.getInterestRate() : product.getInterestRate());
        contract.setCatRate(product.getCatRate());
        contract.setRepayMethod(apply.getRepayMethod());
        contract.setLoanTerm(apply.getLoanTerm());
        contract.setDisburseTime(LocalDateTime.now());
        contract.setDisburseChannel("SPEI");
        contract.setPartnerReqNo(apply.getPartnerReqNo());
        contract.setProcessStatus("DISBURSED");
        contract.setBizStatus(LoanContractStatusEnum.REPAYING.getCode());

        CreditFlowContext flowContext = new CreditFlowContext();
        flowContext.setBizType("DISBURSE");
        flowContext.setBizId(apply.getLoanApplyId());
        flowContext.setBizNo(apply.getApplyNo());
        flowContext.setLoanApply(apply);
        flowContext.setLoanContract(contract);
        flowContext.setCreditLine(lineMapper.selectById(apply.getLineId()));
        flowContext.setProduct(product);
        flowChainExecutor.execute(CreditFlowChainExecutor.DISBURSE_CHAIN, flowContext);
        if (!(flowContext.getResult() instanceof RepayPlanResult plan)) {
            throw new ServiceException("放款链未生成有效还款计划");
        }
        loanContractMapper.insert(contract);
        bizStatusLogService.recordTransition("LOAN_CONTRACT", contract.getLoanContractId(), contract.getBillNo(),
            null, contract.getProcessStatus(), null, contract.getBizStatus(), "DISBURSE_SUCCESS", "system",
            apply.getRiskDecisionId(), StringUtils.blankToDefault(apply.getLoanRequestId(), apply.getPartnerReqNo()));

        plan.getSchedules().forEach(schedule -> {
            schedule.setLoanContractId(contract.getLoanContractId());
            scheduleMapper.insert(schedule);
        });

        apply.setBizStatus(LoanBizStatusEnum.DISBURSED.getCode());
        apply.setProcessStatus(ProcessStatusEnum.SUCCESS.getCode());
        updateApply(apply, ProcessStatusEnum.PROCESSING.getCode(), LoanBizStatusEnum.TO_DISBURSE.getCode(),
            "DISBURSE_SUCCESS", "system", StringUtils.blankToDefault(apply.getLoanRequestId(), apply.getPartnerReqNo()));
        outboxEventService.enqueuePostloanEvent(CreditRiskEventFactory.loanDisbursed(contract));
        mallNotifyService.notifyLoanResult(apply, contract.getBillNo(), "SUCCESS", "放款成功");
    }

    /**
     * 商城分期用信受理: 按商城订单号与用信请求号幂等创建申请，最终通过后继续放款。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public RemoteLoanApplyVo applyLoan(RemoteLoanApplyBo request) {
        validateLoanRequest(request);
        LoanApply exist = applyMapper.lambda()
            .eq(LoanApply::getPartnerReqNo, request.getMallOrderNo()).one();
        if (exist != null) {
            validateRepeatedRequest(request, exist);
            if (LoanBizStatusEnum.TO_DISBURSE.getCode().equals(exist.getBizStatus())) {
                disburse(exist.getLoanApplyId());
                exist = requiredApply(exist.getLoanApplyId());
            }
            return toRemoteResult(exist, true);
        }

        CreditContract contract = creditContractMapper.lambda()
            .eq(CreditContract::getContractNo, request.getCreditContractNo()).one();
        if (contract == null) {
            throw new ServiceException("授信合同不存在");
        }
        CreditLine line = lineMapper.lambda()
            .eq(CreditLine::getCreditContractId, contract.getContractId()).one();
        if (line == null) {
            throw new ServiceException("额度账户不存在");
        }
        CreditProduct product = productMapper.selectById(contract.getProductId());

        LoanApply apply = new LoanApply();
        apply.setApplyNo("LA" + IdWorker.getId());
        apply.setCreditContractId(contract.getContractId());
        apply.setLineId(line.getLineId());
        apply.setCustomerId(contract.getCustomerId());
        apply.setProductId(contract.getProductId());
        apply.setLoanAmount(request.getLoanAmount());
        apply.setCurrency(contract.getCurrency());
        apply.setLoanTerm(request.getTerm());
        apply.setRepayMethod(product != null ? product.getRepayMethod() : null);
        apply.setInterestRate(contract.getInterestRate());
        apply.setPurpose("分期购买");
        apply.setApplyChannel("MALL");
        apply.setPartnerReqNo(request.getMallOrderNo());
        apply.setLoanRequestId(request.getLoanRequestId());
        apply.setProcessStatus(ProcessStatusEnum.PENDING.getCode());
        apply.setBizStatus(LoanBizStatusEnum.APPLYING.getCode());
        applyMapper.insert(apply);
        bizStatusLogService.recordTransition("LOAN", apply.getLoanApplyId(), apply.getApplyNo(),
            null, apply.getProcessStatus(), null, apply.getBizStatus(), "MALL_LOAN_INTAKE", "mall",
            null, request.getLoanRequestId());

        LoanApplyBo bo = new LoanApplyBo();
        bo.setLoanApplyId(apply.getLoanApplyId());
        approve(bo);
        apply = requiredApply(apply.getLoanApplyId());
        if (LoanBizStatusEnum.TO_DISBURSE.getCode().equals(apply.getBizStatus())) {
            disburse(apply.getLoanApplyId());
            apply = requiredApply(apply.getLoanApplyId());
        }
        return toRemoteResult(apply, false);
    }

    @Override
    public RemoteLoanApplyVo getLoanApply(String mallOrderNo, String loanRequestId) {
        if (StringUtils.isBlank(mallOrderNo) || StringUtils.isBlank(loanRequestId)) {
            throw new ServiceException("商城订单号与用信请求号不能为空");
        }
        LoanApply apply = applyMapper.lambda()
            .eq(LoanApply::getPartnerReqNo, mallOrderNo)
            .eq(LoanApply::getLoanRequestId, loanRequestId).one();
        if (apply == null) {
            RemoteLoanApplyVo notFound = new RemoteLoanApplyVo();
            notFound.setLoanRequestId(loanRequestId);
            notFound.setStatus("NOT_FOUND");
            notFound.setDuplicated(false);
            notFound.setMessage("用信申请不存在");
            return notFound;
        }
        return toRemoteResult(apply, false);
    }

    private void validateLoanRequest(RemoteLoanApplyBo request) {
        if (request == null || StringUtils.isBlank(request.getCreditContractNo())
            || StringUtils.isBlank(request.getMallOrderNo()) || StringUtils.isBlank(request.getLoanRequestId())) {
            throw new ServiceException("授信合同号、商城订单号与用信请求号不能为空");
        }
        if (request.getLoanAmount() == null || request.getLoanAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("用信金额必须大于零");
        }
        if (request.getTerm() == null || request.getTerm() <= 0) {
            throw new ServiceException("用信期数必须大于零");
        }
    }

    private void validateRepeatedRequest(RemoteLoanApplyBo request, LoanApply exist) {
        if (StringUtils.notEquals(request.getLoanRequestId(), exist.getLoanRequestId())
            || exist.getLoanAmount() == null || request.getLoanAmount().compareTo(exist.getLoanAmount()) != 0
            || !Objects.equals(request.getTerm(), exist.getLoanTerm())) {
            throw new ServiceException("同一商城订单的用信请求号、金额或期数不一致");
        }
        CreditContract contract = creditContractMapper.selectById(exist.getCreditContractId());
        if (contract == null || StringUtils.notEquals(request.getCreditContractNo(), contract.getContractNo())) {
            throw new ServiceException("同一商城订单的授信合同不一致");
        }
    }

    private RemoteLoanApplyVo toRemoteResult(LoanApply apply, boolean duplicated) {
        LoanContract contract = loanContractMapper.lambda()
            .eq(LoanContract::getLoanApplyId, apply.getLoanApplyId()).one();
        RemoteLoanApplyVo result = new RemoteLoanApplyVo();
        result.setLoanApplyId(apply.getLoanApplyId());
        result.setApplyNo(apply.getApplyNo());
        result.setLoanRequestId(apply.getLoanRequestId());
        result.setProcessStatus(apply.getProcessStatus());
        result.setBizStatus(apply.getBizStatus());
        result.setDuplicated(duplicated);
        if (contract != null) {
            result.setStatus("SUCCESS");
            result.setBillNo(contract.getBillNo());
            result.setMessage("放款成功");
        } else if (LoanBizStatusEnum.REJECTED.getCode().equals(apply.getBizStatus())) {
            result.setStatus("REJECTED");
            result.setMessage(StringUtils.blankToDefault(apply.getApproveOpinion(), "用信审批拒绝"));
        } else {
            result.setStatus("ACCEPTED");
            result.setMessage(ProcessStatusEnum.FAIL.getCode().equals(apply.getProcessStatus())
                ? "用信处理失败,等待恢复" : "用信已受理,等待最终处理结果");
        }
        return result;
    }

    private String validateCurrentBusiness(LoanApply apply) {
        if (apply.getRiskDecisionId() == null || !"PASS".equals(apply.getRiskResult())
            || !"Y".equals(apply.getRiskFinalFlag())
            || !ProcessStatusEnum.SUCCESS.getCode().equals(apply.getRiskProcessStatus())) {
            return "用信尚未取得最终风险通过结论";
        }
        CreditLine line = lineMapper.selectById(apply.getLineId());
        if (line == null) {
            return "额度账户不存在";
        }
        if (StringUtils.notEquals(CreditLineStatusEnum.NORMAL.getCode(), line.getBizStatus())) {
            return "额度状态不可用,当前状态:" + line.getBizStatus();
        }
        if (line.getAvailableAmount() == null || apply.getLoanAmount() == null
            || line.getAvailableAmount().compareTo(apply.getLoanAmount()) < 0) {
            return "可用额度不足";
        }
        if (!Objects.equals(line.getCreditContractId(), apply.getCreditContractId())
            || !Objects.equals(line.getCustomerId(), apply.getCustomerId())
            || !Objects.equals(line.getProductId(), apply.getProductId())) {
            return "额度账户与用信的授信合同、客户或产品不一致";
        }
        if (StringUtils.isNotBlank(line.getCurrency())
            && StringUtils.notEquals(line.getCurrency(), apply.getCurrency())) {
            return "额度账户与用信币种不一致";
        }
        LocalDateTime now = LocalDateTime.now();
        if (line.getEffectiveDate() != null && line.getEffectiveDate().isAfter(now)
            || line.getExpireDate() != null && line.getExpireDate().isBefore(now)) {
            return "额度账户不在有效期内";
        }
        CreditContract creditContract = creditContractMapper.selectById(apply.getCreditContractId());
        if (creditContract == null) {
            return "授信合同不存在";
        }
        if (StringUtils.notEquals(CreditContractStatusEnum.EFFECTIVE.getCode(), creditContract.getBizStatus())) {
            return "授信合同未生效,当前状态:" + creditContract.getBizStatus();
        }
        if (!Objects.equals(creditContract.getCustomerId(), apply.getCustomerId())
            || !Objects.equals(creditContract.getProductId(), apply.getProductId())) {
            return "授信合同与用信客户或产品不一致";
        }
        if (StringUtils.isNotBlank(creditContract.getCurrency())
            && StringUtils.notEquals(creditContract.getCurrency(), apply.getCurrency())) {
            return "授信合同与用信币种不一致";
        }
        if (creditContract.getEffectiveDate() != null && creditContract.getEffectiveDate().isAfter(now)
            || creditContract.getExpireDate() != null && creditContract.getExpireDate().isBefore(now)) {
            return "授信合同不在有效期内";
        }
        CreditProduct product = productMapper.selectById(apply.getProductId());
        if (product == null || StringUtils.notEquals(ProductStatusEnum.ON_SHELF.getCode(), product.getBizStatus())) {
            return "用信产品不存在或已下架";
        }
        if (product.getEffectiveDate() != null && product.getEffectiveDate().isAfter(now)
            || product.getExpireDate() != null && product.getExpireDate().isBefore(now)) {
            return "用信产品不在有效期内";
        }
        if (StringUtils.isNotBlank(product.getCurrency())
            && StringUtils.notEquals(product.getCurrency(), apply.getCurrency())) {
            return "用信与产品币种不一致";
        }
        if (product.getMinAmount() != null && apply.getLoanAmount().compareTo(product.getMinAmount()) < 0
            || product.getMaxAmount() != null && apply.getLoanAmount().compareTo(product.getMaxAmount()) > 0) {
            return "用信金额超出产品区间";
        }
        if (apply.getLoanTerm() == null || product.getMinTerm() != null && apply.getLoanTerm() < product.getMinTerm()
            || product.getMaxTerm() != null && apply.getLoanTerm() > product.getMaxTerm()) {
            return "用信期限超出产品区间";
        }
        if (apply.getInterestRate() != null && product.getInterestRate() != null
            && apply.getInterestRate().compareTo(product.getInterestRate()) != 0) {
            return "用信利率不符合产品约束";
        }
        return null;
    }

    private void updateApply(LoanApply apply, String fromProcess, String fromBiz,
                             String action, String operator, String eventId) {
        applyMapper.updateById(apply);
        bizStatusLogService.recordTransition("LOAN", apply.getLoanApplyId(), apply.getApplyNo(),
            fromProcess, apply.getProcessStatus(), fromBiz, apply.getBizStatus(),
            action, eventId != null && eventId.startsWith("RECONCILE:") ? "snail-job" : operator,
            apply.getRiskDecisionId(), eventId);
    }

    private LoanApply requiredApply(Long loanApplyId) {
        LoanApply apply = applyMapper.selectById(loanApplyId);
        if (apply == null) {
            throw new ServiceException("用信申请不存在");
        }
        return apply;
    }

    private void blockRiskRoute(LoanApply apply, String error, String eventId) {
        String fromProcess = apply.getProcessStatus();
        String fromBiz = apply.getBizStatus();
        apply.setProcessStatus(ProcessStatusEnum.FAIL.getCode());
        apply.setBizStatus(LoanBizStatusEnum.APPLYING.getCode());
        apply.setApproveOpinion(error);
        updateApply(apply, fromProcess, fromBiz, "LOAN_RISK_ROUTE_BLOCK", "risk-system", eventId);
        recordRisk(apply, "LOAN_RISK", "RISK_FAIL", error);
    }

    private void assertDecisionMatches(LoanApply apply, RiskResult result) {
        if (apply.getRiskDecisionId() != null && result.getDecisionId() != null
            && !Objects.equals(apply.getRiskDecisionId(), result.getDecisionId())) {
            throw new ServiceException("风险决策与用信申请已有决策关联不一致");
        }
    }

    private boolean isDuplicate(LoanApply apply, RiskResult result, String summary) {
        return apply.getRiskProcessStatus() != null
            && Objects.equals(apply.getRiskDecisionId(), result.getDecisionId())
            && Objects.equals(apply.getRiskProcessStatus(), result.getProcessStatus())
            && Objects.equals(apply.getRiskResult(), result.getRiskResult())
            && Objects.equals(apply.getRiskFinalFlag(), Boolean.TRUE.equals(result.getFinalFlag()) ? "Y" : "N")
            && Objects.equals(apply.getRiskReasonSummary(), summary);
    }

    private void fillRiskSummary(LoanApply apply, RiskResult result, String summary) {
        apply.setRiskDecisionId(result.getDecisionId());
        apply.setRiskScore(result.getScore() == null ? null :
            result.getScore().setScale(0, RoundingMode.HALF_UP).intValue());
        apply.setRiskResult(result.getRiskResult());
        apply.setRiskProcessStatus(result.getProcessStatus());
        apply.setRiskFinalFlag(Boolean.TRUE.equals(result.getFinalFlag()) ? "Y" : "N");
        apply.setRiskReasonSummary(summary);
    }

    private String reasonSummary(RiskResult result) {
        String value = result.getReasons() == null || result.getReasons().isEmpty()
            ? result.getDegrade() : String.join(",", result.getReasons());
        if (StringUtils.isBlank(value)) {
            value = "无";
        }
        return value.substring(0, Math.min(value.length(), 1000));
    }

    private void recordRisk(LoanApply apply, String node, String action, String opinion) {
        approveLogService.recordRisk("LOAN", apply.getLoanApplyId(), apply.getApplyNo(), node,
            StringUtils.blankToDefault(apply.getApprover(), "risk-system"), action, opinion,
            apply.getRiskDecisionId());
    }
}

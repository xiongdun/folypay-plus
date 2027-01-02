package com.folypay.credit.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.credit.api.domain.RemoteLoanApplyBo;
import com.folypay.credit.api.domain.RemoteLoanApplyVo;
import com.folypay.credit.core.CreditRiskEventFactory;
import com.folypay.credit.core.payment.PaymentPrivacy;
import com.folypay.credit.core.RepayPlanEngine;
import com.folypay.credit.core.RepayPlanResult;
import com.folypay.credit.core.RiskDecisionRequestFactory;
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.config.properties.CreditLoanProperties;
import com.folypay.credit.domain.CreditCustomer;
import com.folypay.credit.core.RiskService;
import com.folypay.credit.domain.CreditContract;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.CreditOutboxEvent;
import com.folypay.credit.domain.LoanApply;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.CreditPaymentOrder;
import com.folypay.credit.domain.bo.LoanApplyBo;
import com.folypay.credit.domain.vo.LoanApplyVo;
import com.folypay.credit.domain.vo.CreditPaymentOrderVo;
import com.folypay.credit.domain.bo.PaymentCreateBo;
import com.folypay.credit.enums.CreditContractStatusEnum;
import com.folypay.credit.enums.CustomerBizStatusEnum;
import com.folypay.credit.enums.CreditLineStatusEnum;
import com.folypay.credit.enums.LoanBizStatusEnum;
import com.folypay.credit.enums.LoanContractStatusEnum;
import com.folypay.credit.enums.ProcessStatusEnum;
import com.folypay.credit.enums.ProductStatusEnum;
import com.folypay.credit.liteflow.CreditFlowChainExecutor;
import com.folypay.credit.liteflow.CreditFlowContext;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditCustomerMapper;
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
import com.folypay.credit.service.IPaymentApplicationService;
import com.folypay.credit.service.ILoanApplyService;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/**
 * 用信申请 服务层实现。
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Slf4j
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
    private final IPaymentApplicationService paymentApplicationService;
    private final ExecutorService disburseExecutor = Executors.newVirtualThreadPerTaskExecutor();

    @Autowired(required = false)
    private CreditLoanProperties loanProperties;
    @Autowired(required = false)
    private CreditCustomerMapper customerMapper;
    @Autowired(required = false)
    private JsonMapper jsonMapper = JsonMapper.builder().build();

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
        throw new ServiceException("管理端已禁用通用用信编辑，请使用用信审批/放款专用命令");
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
        approveInternal(bo, false);
    }

    private void approveInternal(LoanApplyBo bo, boolean reEvaluateRisk) {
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
            if (reEvaluateRisk) {
                RiskResult existing = riskService.getDecision("LOAN", apply.getApplyNo());
                result = isFinalRiskDecision(existing) ? existing
                    : submitWithFixedSnapshot(apply);
            } else if (apply.getRiskDecisionId() != null
                || ProcessStatusEnum.FAIL.getCode().equals(apply.getProcessStatus())) {
                result = riskService.getDecision("LOAN", apply.getApplyNo());
                if (result == null && apply.getRiskDecisionId() == null) {
                    result = submitWithFixedSnapshot(apply);
                }
            } else {
                result = submitWithFixedSnapshot(apply);
            }
        } catch (RuntimeException exception) {
            log.warn("用信风控评估异常,applyNo={},reEvaluateRisk={},error={}",
                apply.getApplyNo(), reEvaluateRisk, exception.getMessage(), exception);
            result = RiskResult.technicalFailure(apply.getApplyNo(), PaymentPrivacy.errorMessage(exception));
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
            disburseAfterCommit(loanApplyId);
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
        Long previousDecisionId = apply.getRiskDecisionId();
        LocalDateTime previousApproveTime = apply.getApproveTime();
        LocalDateTime previousExpireTime = apply.getRiskDecisionExpireTime();
        fillRiskSummary(apply, actual, summary);
        if ("FAIL".equals(actual.getProcessStatus()) || "FAIL".equals(actual.getRiskResult())) {
            apply.setProcessStatus(ProcessStatusEnum.FAIL.getCode());
            apply.setBizStatus(LoanBizStatusEnum.APPLYING.getCode());
            apply.setApproveOpinion(StringUtils.substring(summary, 0, 500));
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
            apply.setApproveOpinion(StringUtils.substring(summary, 0, 500));
            updateApply(apply, fromProcess, fromBiz, "LOAN_RISK_FINAL_REJECT", "risk-system", actual.getEventId());
            recordRisk(apply, "LOAN_RISK", "REJECT", summary);
            if (isMallApply(apply)) {
                mallNotifyService.notifyLoanResult(apply, null, "REJECTED", summary);
            }
            return;
        }
        if ("PASS".equals(actual.getRiskResult()) && Boolean.TRUE.equals(actual.getFinalFlag())
            && ProcessStatusEnum.SUCCESS.getCode().equals(actual.getProcessStatus())) {
            BigDecimal approvedAmount = actual.effectiveSuggestAmount() != null
                ? actual.effectiveSuggestAmount() : apply.getLoanAmount();
            Integer approvedTerm = actual.suggestTerm() != null
                ? actual.suggestTerm() : apply.getLoanTerm();
            BigDecimal approvedRate = actual.effectiveSuggestRate() != null
                ? actual.effectiveSuggestRate() : apply.getInterestRate();
            apply.setLoanAmount(approvedAmount);
            apply.setLoanTerm(approvedTerm);
            apply.setInterestRate(approvedRate);
            apply.setApprovedAmount(approvedAmount);
            apply.setApprovedTerm(approvedTerm);
            apply.setApprovedRate(approvedRate);
            if (!Objects.equals(previousDecisionId, actual.getDecisionId()) || previousApproveTime == null) {
                LocalDateTime decisionTime = LocalDateTime.now();
                apply.setApproveTime(decisionTime);
                apply.setRiskDecisionExpireTime(decisionTime.plusMinutes(decisionValidityMinutes()));
            } else {
                apply.setApproveTime(previousApproveTime);
                apply.setRiskDecisionExpireTime(previousExpireTime != null ? previousExpireTime
                    : previousApproveTime.plusMinutes(decisionValidityMinutes()));
            }
            String error = validateCurrentBusiness(apply);
            if (error != null) {
                blockRiskRoute(apply, error, actual.getEventId());
                return;
            }
            apply.setApprover(StringUtils.blankToDefault(bo.getApprover(), "risk-system"));
            apply.setApproveOpinion(StringUtils.blankToDefault(bo.getApproveOpinion(), "最终风险通过，进入待放款"));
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
     * 放款前独立校验后只创建/恢复统一支付交易；外部渠道调用和本地账务均不在此方法持有事务。
     * 确定失败可使用新请求号重试，未知结果只按原交易查单，绝不直接生成借据或占用额度。
     */
    @Override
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

        String baseRequestNo = StringUtils.blankToDefault(apply.getLoanRequestId(), apply.getApplyNo());
        Long retryOf = null;
        String requestNo = baseRequestNo;
        CreditPaymentOrderVo existing = null;
        for (int attempt = 1; attempt <= 100; attempt++) {
            requestNo = attempt == 1 ? baseRequestNo : baseRequestNo + ":R" + attempt;
            existing = paymentApplicationService.getByBusinessRequest("DISBURSEMENT", requestNo);
            if (existing == null) {
                break;
            }
            CreditPaymentOrderVo current = existing;
            if (List.of("FAILED", "EXPIRED").contains(existing.getStatus())) {
                if (!"POSTED".equals(existing.getLocalPostingStatus())) {
                    current = paymentApplicationService.recover(existing.getPaymentOrderId());
                }
                if (!"POSTED".equals(current.getLocalPostingStatus())
                    || !List.of("FAILED", "EXPIRED").contains(current.getStatus())) {
                    return;
                }
                retryOf = existing.getPaymentOrderId();
                existing = null;
                continue;
            }
            paymentApplicationService.recover(existing.getPaymentOrderId());
            return;
        }
        if (existing != null) {
            throw new ServiceException("放款支付重试请求号已耗尽,需人工核对");
        }
        PaymentCreateBo payment = new PaymentCreateBo();
        payment.setPaymentType("DISBURSEMENT");
        payment.setBusinessRequestNo(requestNo);
        payment.setBusinessNo(apply.getApplyNo());
        payment.setBusinessId(apply.getLoanApplyId());
        payment.setCustomerId(apply.getCustomerId());
        payment.setCreditContractId(apply.getCreditContractId());
        payment.setLoanApplyId(apply.getLoanApplyId());
        payment.setMallOrderNo(apply.getPartnerReqNo());
        payment.setAmount(apply.getLoanAmount());
        payment.setCurrency(apply.getCurrency());
        payment.setRetryOfOrderId(retryOf);
        try {
            paymentApplicationService.create(payment);
        } catch (RuntimeException exception) {
            CreditPaymentOrderVo persisted = paymentApplicationService.getByBusinessRequest("DISBURSEMENT", requestNo);
            if (persisted != null) {
                log.warn("放款支付交易已创建但响应异常,等待原交易恢复,paymentOrderId={},code={}",
                    persisted.getPaymentOrderId(), exception.getClass().getSimpleName());
                return;
            }
            LoanApply current = requiredApply(loanApplyId);
            if (ProcessStatusEnum.PROCESSING.getCode().equals(current.getProcessStatus())
                && LoanBizStatusEnum.TO_DISBURSE.getCode().equals(current.getBizStatus())) {
                current.setProcessStatus(ProcessStatusEnum.FAIL.getCode());
                applyMapper.updateById(current);
                bizStatusLogService.recordTransition("LOAN", current.getLoanApplyId(), current.getApplyNo(),
                    ProcessStatusEnum.PROCESSING.getCode(), ProcessStatusEnum.FAIL.getCode(),
                    current.getBizStatus(), current.getBizStatus(), "DISBURSE_PAYMENT_CONFIG_FAILED",
                    "system", current.getRiskDecisionId(), requestNo);
            }
            String safe = PaymentPrivacy.errorMessage(exception);
            approveLogService.recordIndependent("LOAN", loanApplyId, apply.getApplyNo(),
                "DISBURSE_PAYMENT_CREATE", "system", "FAILED",
                "支付交易创建失败:" + safe, apply.getRiskDecisionId());
            throw new ServiceException("支付交易创建失败:" + safe);
        }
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
                disburseAfterCommit(exist.getLoanApplyId());
                exist = requiredApply(exist.getLoanApplyId());
            } else if (LoanBizStatusEnum.APPLYING.getCode().equals(exist.getBizStatus())
                && (ProcessStatusEnum.FAIL.getCode().equals(exist.getProcessStatus())
                || ProcessStatusEnum.PENDING.getCode().equals(exist.getProcessStatus()))) {
                LoanApplyBo retry = new LoanApplyBo();
                retry.setLoanApplyId(exist.getLoanApplyId());
                retry.setApprover("risk-system");
                approveInternal(retry, true);
                exist = requiredApply(exist.getLoanApplyId());
                if (LoanBizStatusEnum.TO_DISBURSE.getCode().equals(exist.getBizStatus())) {
                    disburseAfterCommit(exist.getLoanApplyId());
                    exist = requiredApply(exist.getLoanApplyId());
                }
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
            disburseAfterCommit(apply.getLoanApplyId());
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
            if (ProcessStatusEnum.FAIL.getCode().equals(apply.getProcessStatus())) {
                String reason = StringUtils.blankToDefault(apply.getApproveOpinion(),
                    apply.getRiskReasonSummary());
                if (StringUtils.isBlank(reason) || "无".equals(reason)) {
                    reason = "用信处理失败,等待恢复";
                }
                result.setMessage(StringUtils.substring(reason, 0, 500));
            } else {
                result.setMessage("用信已受理,等待最终处理结果");
            }
        }
        return result;
    }

    private RiskResult submitWithFixedSnapshot(LoanApply apply) {
        RemoteRiskDecisionBo request = fixedSnapshotRequest(apply);
        CreditOutboxEvent outbox = ensureLoanOutbox(apply, request);
        RiskResult result = riskService.evaluate(request);
        if (outbox != null && outbox.getOutboxId() != null && result != null
            && result.getDecisionId() != null && isPendingRiskResult(result)) {
            outboxEventService.markSubmitted(outbox.getOutboxId(), result.getDecisionId());
        }
        return result;
    }

    private CreditOutboxEvent ensureLoanOutbox(LoanApply apply, RemoteRiskDecisionBo request) {
        String requestId = StringUtils.blankToDefault(request.getRequestId(), apply.getApplyNo());
        CreditOutboxEvent existing = outboxEventService.queryDecisionRequest("LOAN", requestId);
        if (existing != null) {
            return existing;
        }
        return outboxEventService.enqueueDecisionRequest(request, "LOAN", String.valueOf(apply.getLoanApplyId()));
    }

    private boolean isPendingRiskResult(RiskResult result) {
        String status = result.getProcessStatus();
        return "PENDING".equalsIgnoreCase(status) || "PROCESSING".equalsIgnoreCase(status)
            || "WAITING_DATA".equalsIgnoreCase(status);
    }

    private RemoteRiskDecisionBo fixedSnapshotRequest(LoanApply apply) {
        RemoteRiskDecisionBo request = loadFixedSnapshot(apply);
        if (request == null) {
            request = requestFactory.loanSnapshot(apply);
            if (request == null) {
                throw new ServiceException("用信风险快照构造失败");
            }
            String snapshotJson = jsonMapper().writeValueAsString(request);
            apply.setRiskSnapshot(snapshotJson);
            apply.setRiskSnapshotHash(EncryptUtils.encryptBySha256(snapshotJson));
            apply.setRiskSnapshotTime(LocalDateTime.now());
            applyMapper.updateById(apply);
        }
        return request;
    }

    private RemoteRiskDecisionBo loadFixedSnapshot(LoanApply apply) {
        if (StringUtils.isBlank(apply.getRiskSnapshot())) {
            return null;
        }
        String snapshotJson = apply.getRiskSnapshot();
        if (StringUtils.isBlank(apply.getRiskSnapshotHash())
            || !apply.getRiskSnapshotHash().equalsIgnoreCase(EncryptUtils.encryptBySha256(snapshotJson))) {
            throw new ServiceException("用信风险快照哈希校验失败");
        }
        try {
            return jsonMapper().readValue(snapshotJson, RemoteRiskDecisionBo.class);
        } catch (RuntimeException exception) {
            throw new ServiceException("用信风险快照解析失败");
        }
    }

    private JsonMapper jsonMapper() {
        return jsonMapper != null ? jsonMapper : JsonMapper.builder().build();
    }

    private long decisionValidityMinutes() {
        return loanProperties == null || loanProperties.getRiskDecisionValidityMinutes() <= 0
            ? 30L : loanProperties.getRiskDecisionValidityMinutes();
    }

    private String validateCurrentBusiness(LoanApply apply) {
        if (apply.getRiskDecisionId() == null || !"PASS".equals(apply.getRiskResult())
            || !"Y".equals(apply.getRiskFinalFlag())
            || !ProcessStatusEnum.SUCCESS.getCode().equals(apply.getRiskProcessStatus())) {
            return "用信尚未取得最终风险通过结论";
        }
        LocalDateTime now = LocalDateTime.now();
        if (apply.getRiskDecisionExpireTime() != null) {
            if (apply.getRiskDecisionExpireTime().isBefore(now)) {
                return "风险决策已过期，请重新发起风险决策";
            }
        } else if (apply.getApproveTime() != null) {
            if (apply.getApproveTime().plusMinutes(decisionValidityMinutes()).isBefore(now)) {
                return "风险决策已过期，请重新发起风险决策";
            }
        } else {
            return "风险决策缺少完成时间，无法校验决策有效期";
        }
        if (apply.getApprovedAmount() == null || apply.getApprovedAmount().compareTo(BigDecimal.ZERO) <= 0) {
            return "缺少有效的风险批准金额";
        }
        if (apply.getApprovedTerm() == null || apply.getApprovedTerm() <= 0) {
            return "缺少有效的风险批准期限";
        }
        if (apply.getApprovedRate() == null || apply.getApprovedRate().compareTo(BigDecimal.ZERO) < 0) {
            return "缺少有效的风险批准利率";
        }
        if (apply.getLoanAmount() == null || apply.getLoanAmount().compareTo(apply.getApprovedAmount()) != 0) {
            return "实际放款金额与风险批准金额不一致";
        }
        if (!Objects.equals(apply.getLoanTerm(), apply.getApprovedTerm())) {
            return "实际放款期限与风险批准期限不一致";
        }
        if (apply.getInterestRate() == null || apply.getInterestRate().compareTo(apply.getApprovedRate()) != 0) {
            return "实际放款利率与风险批准利率不一致";
        }
        if (loanProperties == null || loanProperties.isRecheckCustomerStatus()) {
            CreditCustomer customer = customerMapper == null || apply.getCustomerId() == null ? null
                : customerMapper.selectLatestByCustomerId(apply.getCustomerId());
            if (customer != null && StringUtils.isNotBlank(customer.getBizStatus())
                && StringUtils.notEquals(CustomerBizStatusEnum.NORMAL.getCode(), customer.getBizStatus())) {
                return "客户状态异常,当前状态:" + customer.getBizStatus();
            }
        }
        CreditLine line = lineMapper.selectById(apply.getLineId());
        if (line == null) {
            return "额度账户不存在";
        }
        if (CreditLineStatusEnum.FROZEN.getCode().equals(line.getBizStatus())) {
            return "额度状态不可用,当前额度已冻结:" + line.getBizStatus();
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

    private void disburseAfterCommit(Long loanApplyId) {
        Runnable dispatch = () -> {
            try {
                disburse(loanApplyId);
            } catch (RuntimeException exception) {
                log.warn("放款支付受理失败,等待可恢复查询,loanApplyId={},code={},message={}",
                    loanApplyId, exception.getClass().getSimpleName(), PaymentPrivacy.errorMessage(exception));
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    try {
                        disburseExecutor.execute(dispatch);
                    } catch (RejectedExecutionException exception) {
                        log.warn("放款提交后异步触发被拒绝,等待可恢复查询,loanApplyId={}", loanApplyId, exception);
                    }
                }
            });
        } else {
            dispatch.run();
        }
    }

    @PreDestroy
    public void shutdownDisburseExecutor() {
        disburseExecutor.shutdown();
    }

    private void blockRiskRoute(LoanApply apply, String error, String eventId) {
        String fromProcess = apply.getProcessStatus();
        String fromBiz = apply.getBizStatus();
        apply.setProcessStatus(ProcessStatusEnum.FAIL.getCode());
        apply.setBizStatus(LoanBizStatusEnum.APPLYING.getCode());
        apply.setApproveOpinion(StringUtils.substring(error, 0, 500));
        updateApply(apply, fromProcess, fromBiz, "LOAN_RISK_ROUTE_BLOCK", "risk-system", eventId);
        recordRisk(apply, "LOAN_RISK", "RISK_FAIL", error);
    }

    private void assertDecisionMatches(LoanApply apply, RiskResult result) {
        if (apply.getRiskDecisionId() != null && result.getDecisionId() != null
            && !Objects.equals(apply.getRiskDecisionId(), result.getDecisionId())) {
            throw new ServiceException("风险决策与用信申请已有决策关联不一致");
        }
    }

    private boolean isFinalRiskDecision(RiskResult result) {
        return result != null && result.getDecisionId() != null
            && ProcessStatusEnum.SUCCESS.getCode().equals(result.getProcessStatus())
            && Boolean.TRUE.equals(result.getFinalFlag())
            && ("PASS".equals(result.getRiskResult()) || "REJECT".equals(result.getRiskResult()));
    }

    private boolean isDuplicate(LoanApply apply, RiskResult result, String summary) {
        return !ProcessStatusEnum.FAIL.getCode().equals(apply.getProcessStatus())
            && apply.getRiskProcessStatus() != null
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

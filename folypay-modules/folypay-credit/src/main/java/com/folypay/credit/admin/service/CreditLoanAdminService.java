package com.folypay.credit.admin.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.credit.admin.domain.bo.CreditAdminCommandBo;
import com.folypay.credit.admin.domain.bo.CreditGrantCommandBo;
import com.folypay.credit.admin.domain.vo.CreditCommandReceiptVo;
import com.folypay.credit.admin.domain.vo.CreditLoanAdminDetailVo;
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.core.RiskService;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditContract;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.CreditPaymentOrder;
import com.folypay.credit.domain.LoanApply;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.RepayApply;
import com.folypay.credit.domain.RepaySchedule;
import com.folypay.credit.domain.bo.LoanApplyBo;
import com.folypay.credit.domain.vo.CreditApplyVo;
import com.folypay.credit.domain.vo.CreditPaymentOrderVo;
import com.folypay.credit.domain.vo.LoanApplyVo;
import com.folypay.credit.domain.vo.LoanContractVo;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.mapper.CreditPaymentOrderMapper;
import com.folypay.credit.mapper.LoanApplyMapper;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.mapper.RepayApplyMapper;
import com.folypay.credit.mapper.RepayScheduleMapper;
import com.folypay.credit.service.ILoanApplyService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 用信/借据运营读模型与受控命令。放款仍由原领域统一支付交易驱动，不存在强制成功入口。
 */
@Service
@RequiredArgsConstructor
public class CreditLoanAdminService {

    private final LoanApplyMapper loanApplyMapper;
    private final LoanContractMapper loanContractMapper;
    private final CreditContractMapper creditContractMapper;
    private final CreditApplyMapper creditApplyMapper;
    private final CreditLineMapper lineMapper;
    private final RepayScheduleMapper scheduleMapper;
    private final RepayApplyMapper repayApplyMapper;
    private final CreditPaymentOrderMapper paymentOrderMapper;
    private final ILoanApplyService loanApplyService;
    private final CreditAdminCommandExecutor commandExecutor;
    private final CreditRemoteSummaryService remoteSummaryService;
    private final RiskService riskService;

    public PageResult<LoanApplyVo> page(LoanApplyBo bo, PageQuery pageQuery) {
        Map<String, Object> params = bo.getParams();
        Page<LoanApplyVo> page = loanApplyMapper.selectAdminPage(pageQuery.build(),
            QueryBuilder.lambda(LoanApply.class)
                .eqIfText(LoanApply::getApplyNo, bo.getApplyNo())
                .eqIfText(LoanApply::getPartnerReqNo, bo.getPartnerReqNo())
                .eqIfPresent(LoanApply::getCustomerId, bo.getCustomerId())
                .eqIfPresent(LoanApply::getCreditContractId, bo.getCreditContractId())
                .eqIfText(LoanApply::getProcessStatus, bo.getProcessStatus())
                .eqIfText(LoanApply::getBizStatus, bo.getBizStatus())
                .betweenParams(LoanApply::getCreateTime, params, "beginTime", "endTime")
                .orderByDesc(LoanApply::getLoanApplyId)
                .build());
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    public CreditLoanAdminDetailVo detail(Long loanApplyId) {
        LoanApplyVo apply = requiredApply(loanApplyId);
        CreditLoanAdminDetailVo vo = new CreditLoanAdminDetailVo();
        vo.setApply(apply);
        vo.setApplyVersion(versionOf(apply));

        List<LoanContractVo> contracts = loanContractMapper.selectVoList(QueryBuilder.lambda(LoanContract.class)
            .eq(LoanContract::getLoanApplyId, loanApplyId)
            .orderByDesc(LoanContract::getLoanContractId).build());
        vo.setLoanContracts(contracts);
        LoanContractVo contract = contracts.isEmpty() ? null : contracts.getFirst();
        if (contract != null) {
            vo.setSchedules(scheduleMapper.selectVoList(QueryBuilder.lambda(RepaySchedule.class)
                .eq(RepaySchedule::getLoanContractId, contract.getLoanContractId())
                .orderByAsc(RepaySchedule::getPeriod).build()));
            vo.setRepayApplies(repayApplyMapper.selectVoList(QueryBuilder.lambda(RepayApply.class)
                .eq(RepayApply::getLoanContractId, contract.getLoanContractId())
                .orderByDesc(RepayApply::getRepayApplyId).build()));
        }
        Long loanContractId = contract == null ? null : contract.getLoanContractId();
        vo.setPaymentOrders(paymentOrderMapper.selectVoList(QueryBuilder.lambda(CreditPaymentOrder.class)
            .and(wrapper -> {
                wrapper.eq(CreditPaymentOrder::getLoanApplyId, loanApplyId);
                if (loanContractId != null) {
                    wrapper.or().eq(CreditPaymentOrder::getLoanContractId, loanContractId);
                }
            })
            .orderByDesc(CreditPaymentOrder::getPaymentOrderId).build()));
        List<CreditContract> creditContracts = creditContractMapper.selectList(Wrappers.<CreditContract>lambdaQuery()
            .eq(CreditContract::getContractId, apply.getCreditContractId())
            .last("limit 1"));
        if (!creditContracts.isEmpty()) {
            CreditContract cc = creditContracts.getFirst();
            vo.setCreditContract(creditContractMapper.selectVoById(cc.getContractId()));
            List<CreditApply> applies = creditApplyMapper.selectList(Wrappers.<CreditApply>lambdaQuery()
                .eq(CreditApply::getApplyId, cc.getApplyId()).last("limit 1"));
            if (!applies.isEmpty()) {
                vo.setCreditApply(creditApplyMapper.selectVoById(applies.getFirst().getApplyId()));
            }
        }
        if (apply.getLineId() != null) {
            List<CreditLine> lines = lineMapper.selectList(Wrappers.<CreditLine>lambdaQuery()
                .eq(CreditLine::getLineId, apply.getLineId()).last("limit 1"));
            if (!lines.isEmpty()) {
                vo.setLine(lineMapper.selectVoById(lines.getFirst().getLineId()));
            }
        }
        vo.setRiskSummary(remoteSummaryService.riskSummary("LOAN", apply.getApplyNo()));
        String mallOrderNo = null;
        if ("MALL".equals(apply.getApplyChannel())) {
            mallOrderNo = vo.getCreditApply() != null && StringUtils.isNotBlank(vo.getCreditApply().getMallOrderNo())
                ? vo.getCreditApply().getMallOrderNo() : apply.getPartnerReqNo();
        }
        vo.setMallSummary(remoteSummaryService.mallSummary(mallOrderNo));
        return vo;
    }

    public CreditCommandReceiptVo approve(Long loanApplyId, CreditGrantCommandBo bo, String actorId) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("expectedVersion", bo.getExpectedVersion());
        payload.put("opinion", StringUtils.blankToDefault(bo.getOpinion(), bo.getReason()));
        return commandExecutor.execute(bo.getRequestId(), "LOAN_APPROVE", loanApplyId, actorId, payload, () -> {
            requiredVersion(loanApplyId, bo.getExpectedVersion());
            LoanApplyBo command = new LoanApplyBo();
            command.setLoanApplyId(loanApplyId);
            command.setApprover(actorId);
            command.setApproveOpinion(StringUtils.blankToDefault(bo.getOpinion(), bo.getReason()));
            loanApplyService.approve(command);
            return state(requiredApply(loanApplyId), "LOAN_APPROVE");
        });
    }

    /**
     * 手工按原用信请求号查询风险结果并回写到用信申请，不创建新的风险决策。
     */
    public CreditCommandReceiptVo recover(Long loanApplyId, CreditAdminCommandBo bo, String actorId) {
        if (bo.getReason() == null || bo.getReason().isBlank()) {
            throw new ServiceException("用信恢复原因不能为空");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("expectedVersion", bo.getExpectedVersion());
        payload.put("reason", bo.getReason());
        return commandExecutor.execute(bo.getRequestId(), "LOAN_RECOVER", loanApplyId, actorId, payload, () -> {
            LoanApplyVo latest = requiredVersion(loanApplyId, bo.getExpectedVersion());
            if (!"APPLYING".equals(latest.getBizStatus())) {
                throw new ServiceException("当前业务状态不需要恢复:" + latest.getBizStatus());
            }
            RiskResult result = riskService.getDecision("LOAN", latest.getApplyNo());
            if (result == null) {
                throw new ServiceException("风险结果尚未生成，无法恢复");
            }
            loanApplyService.applyRiskResult(loanApplyId, result);
            LoanApplyVo recovered = requiredApply(loanApplyId);
            Map<String, Object> resultMap = state(recovered, "LOAN_RECOVER");
            resultMap.put("riskDecisionId", recovered.getRiskDecisionId());
            resultMap.put("riskResult", recovered.getRiskResult());
            resultMap.put("riskProcessStatus", recovered.getRiskProcessStatus());
            resultMap.put("riskFinalFlag", recovered.getRiskFinalFlag());
            return resultMap;
        });
    }

    /**
     * 放款仍由既有领域统一支付交易创建/恢复；requestId 与 expectedVersion 仅做专用命令校验和幂等提示，
     * 真正幂等键为原用信请求号/支付交易请求号。
     */
    public Map<String, Object> disburse(Long loanApplyId, CreditAdminCommandBo bo, String actorId) {
        if (bo.getReason() == null || bo.getReason().isBlank()) {
            throw new ServiceException("放款指令原因不能为空");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("expectedVersion", bo.getExpectedVersion());
        payload.put("reason", bo.getReason());
        @SuppressWarnings("unchecked")
        Map<String, Object> result = (Map<String, Object>) commandExecutor.executeResult(bo.getRequestId(),
            "LOAN_DISBURSE", loanApplyId, actorId, payload, () -> {
                LoanApplyVo current = requiredVersion(loanApplyId, bo.getExpectedVersion());
                if (!"TO_DISBURSE".equals(current.getBizStatus()) && !"DISBURSED".equals(current.getBizStatus())
                    && !"REPAYING".equals(current.getBizStatus()) && !"SETTLED".equals(current.getBizStatus())) {
                    throw new ServiceException("当前状态不允许放款:" + current.getBizStatus());
                }
                loanApplyService.disburse(loanApplyId);
                Map<String, Object> currentState = state(requiredApply(loanApplyId), "LOAN_DISBURSE");
                currentState.put("triggeredBy", actorId);
                currentState.put("requestId", bo.getRequestId());
                return currentState;
            });
        return new LinkedHashMap<>(result);
    }

    private LoanApplyVo requiredApply(Long loanApplyId) {
        LoanApplyVo apply = loanApplyId == null ? null : loanApplyMapper.selectAdminById(loanApplyId);
        if (apply == null) {
            throw new ServiceException("用信申请不存在或无权访问");
        }
        return apply;
    }

    private LoanApplyVo requiredVersion(Long loanApplyId, String expectedVersion) {
        LoanApplyVo apply = requiredApply(loanApplyId);
        if (expectedVersion == null || !versionOf(apply).equals(expectedVersion.trim())) {
            throw new ServiceException("用信申请版本已变化，请刷新后重试");
        }
        return apply;
    }

    private Map<String, Object> state(LoanApplyVo apply, String action) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("loanApplyId", apply.getLoanApplyId());
        result.put("action", action);
        result.put("processStatus", apply.getProcessStatus());
        result.put("bizStatus", apply.getBizStatus());
        result.put("applyVersion", versionOf(apply));
        return result;
    }

    private static String versionOf(LoanApplyVo apply) {
        return apply.getUpdateTime() == null ? "" : apply.getUpdateTime().toString();
    }
}

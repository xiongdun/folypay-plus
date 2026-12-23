package com.folypay.credit.admin.domain.vo;

import com.folypay.credit.domain.vo.CreditApplyVo;
import com.folypay.credit.domain.vo.CreditContractVo;
import com.folypay.credit.domain.vo.CreditLineVo;
import com.folypay.credit.domain.vo.CreditPaymentOrderVo;
import com.folypay.credit.domain.vo.LoanApplyVo;
import com.folypay.credit.domain.vo.LoanContractVo;
import com.folypay.credit.domain.vo.RepayApplyVo;
import com.folypay.credit.domain.vo.RepayScheduleVo;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 用信/借据运营详情：关联授信、商城、风险、放款交易、借据及还款计划。
 */
@Data
public class CreditLoanAdminDetailVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private LoanApplyVo apply;

    private String applyVersion;

    private CreditApplyVo creditApply;

    private CreditContractVo creditContract;

    private CreditLineVo line;

    private List<LoanContractVo> loanContracts = new ArrayList<>();

    private List<RepayScheduleVo> schedules = new ArrayList<>();

    private List<RepayApplyVo> repayApplies = new ArrayList<>();

    private List<CreditPaymentOrderVo> paymentOrders = new ArrayList<>();

    private CreditRemoteSummaryVo riskSummary;

    private CreditRemoteSummaryVo mallSummary;
}

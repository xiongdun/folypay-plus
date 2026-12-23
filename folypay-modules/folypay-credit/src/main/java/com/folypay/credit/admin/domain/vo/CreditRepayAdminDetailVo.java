package com.folypay.credit.admin.domain.vo;

import com.folypay.credit.domain.vo.CreditPaymentOrderVo;
import com.folypay.credit.domain.vo.LoanContractVo;
import com.folypay.credit.domain.vo.RepayApplyVo;
import com.folypay.credit.domain.vo.RepayRecordVo;
import com.folypay.credit.domain.vo.RepayScheduleVo;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 还款申请详情：申请双状态、借据、计划分项、支付流水及核销明细。
 */
@Data
public class CreditRepayAdminDetailVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private RepayApplyVo apply;

    private String applyVersion;

    private LoanContractVo loanContract;

    private List<RepayScheduleVo> schedules = new ArrayList<>();

    private List<CreditPaymentOrderVo> paymentOrders = new ArrayList<>();

    private List<RepayRecordVo> records = new ArrayList<>();
}

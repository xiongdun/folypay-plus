package com.folypay.credit.dubbo;

import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import com.folypay.credit.api.RemoteCreditService;
import com.folypay.credit.api.domain.RemoteCreditActionBo;
import com.folypay.credit.api.domain.RemoteCreditActionVo;
import com.folypay.credit.api.domain.RemoteCreditLine;
import com.folypay.credit.api.domain.RemoteLoanApplyBo;
import com.folypay.credit.api.domain.RemoteLoanApplyVo;
import com.folypay.credit.api.domain.RemoteLoanContract;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.credit.api.domain.apply.RemoteApplyResult;
import com.folypay.credit.domain.vo.CreditLineVo;
import com.folypay.credit.domain.vo.LoanContractVo;
import com.folypay.credit.service.ICreditIntakeService;
import com.folypay.credit.service.ICreditLineService;
import com.folypay.credit.service.ICreditRiskActionService;
import com.folypay.credit.service.ILoanApplyService;
import com.folypay.credit.service.ILoanContractService;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

/**
 * 信贷服务远程接口实现
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Service
@DubboService
@RequiredArgsConstructor
public class RemoteCreditServiceImpl implements RemoteCreditService {

    private final ICreditLineService creditLineService;
    private final ILoanContractService loanContractService;
    private final ICreditIntakeService creditIntakeService;
    private final ICreditRiskActionService creditRiskActionService;
    private final ILoanApplyService loanApplyService;

    /**
     * ping
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public String ping() {
        return "folypay-credit 信贷服务 Dubbo 连通正常";
    }

    /**
     * get line by contract id
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public RemoteCreditLine getLineByContractId(Long creditContractId) {
        CreditLineVo vo = creditLineService.selectLineByContractId(creditContractId);
        if (vo == null) {
            return null;
        }
        RemoteCreditLine remote = new RemoteCreditLine();
        BeanUtils.copyProperties(vo, remote);
        return remote;
    }

    /**
     * get loan by bill no
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public RemoteLoanContract getLoanByBillNo(String billNo) {
        LoanContractVo vo = loanContractService.selectContractByBillNo(billNo);
        if (vo == null) {
            return null;
        }
        RemoteLoanContract remote = new RemoteLoanContract();
        BeanUtils.copyProperties(vo, remote);
        return remote;
    }

    /**
     * apply credit
     *
     * @author xiongdun
     * @since 2026/12/13
     */
    @Override
    public RemoteApplyResult applyCredit(RemoteApplyMessage message) {
        return creditIntakeService.applyCredit(message);
    }

    @Override
    public RemoteCreditActionVo executeRiskAction(RemoteCreditActionBo command) {
        return creditRiskActionService.execute(command);
    }

    @Override
    public RemoteCreditActionVo getRiskAction(String actionRequestId) {
        return creditRiskActionService.query(actionRequestId);
    }

    @Override
    public RemoteLoanApplyVo applyLoan(RemoteLoanApplyBo request) {
        return loanApplyService.applyLoan(request);
    }

}

package org.dromara.credit.dubbo;

import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.dromara.credit.api.RemoteCreditService;
import org.dromara.credit.api.domain.RemoteCreditLine;
import org.dromara.credit.api.domain.RemoteLoanContract;
import org.dromara.credit.api.domain.apply.RemoteApplyMessage;
import org.dromara.credit.api.domain.apply.RemoteApplyResult;
import org.dromara.credit.domain.vo.CreditLineVo;
import org.dromara.credit.domain.vo.LoanContractVo;
import org.dromara.credit.service.ICreditIntakeService;
import org.dromara.credit.service.ICreditLineService;
import org.dromara.credit.service.ILoanContractService;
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

}

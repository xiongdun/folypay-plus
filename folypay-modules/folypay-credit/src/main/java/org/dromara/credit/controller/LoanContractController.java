package org.dromara.credit.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.core.domain.R;
import org.dromara.common.mybatis.core.page.PageQuery;
import org.dromara.common.web.core.BaseController;
import org.dromara.credit.domain.bo.LoanContractBo;
import org.dromara.credit.domain.vo.LoanContractVo;
import org.dromara.credit.service.ILoanContractService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 用信合同(借据) 信息操作处理
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/loan/contract")
public class LoanContractController extends BaseController {

    private final ILoanContractService loanContractService;

    /**
     * 获取用信合同列表
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:loan:contract:list")
    @GetMapping("/list")
    public R<PageResult<LoanContractVo>> list(LoanContractBo bo, PageQuery pageQuery) {
        return R.ok(loanContractService.selectPageContractList(bo, pageQuery));
    }

    /**
     * 根据借据ID获取详细信息
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:loan:contract:query")
    @GetMapping("/{loanContractId}")
    public R<LoanContractVo> getInfo(@PathVariable Long loanContractId) {
        return R.ok(loanContractService.selectContractById(loanContractId));
    }

    /**
     * 根据借据编号获取借据
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:loan:contract:query")
    @GetMapping("/byBillNo/{billNo}")
    public R<LoanContractVo> getByBillNo(@PathVariable String billNo) {
        return R.ok(loanContractService.selectContractByBillNo(billNo));
    }

    /**
     * 根据授信合同ID查询全部借据
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:loan:contract:query")
    @GetMapping("/byCredit/{creditContractId}")
    public R<List<LoanContractVo>> getByCredit(@PathVariable Long creditContractId) {
        return R.ok(loanContractService.selectByCreditContractId(creditContractId));
    }

}

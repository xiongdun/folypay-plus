package com.folypay.credit.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.web.core.BaseController;
import com.folypay.credit.domain.bo.CreditContractBo;
import com.folypay.credit.domain.vo.CreditContractVo;
import com.folypay.credit.service.ICreditContractService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 授信合同 信息操作处理
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/grant/contract")
public class CreditContractController extends BaseController {

    private final ICreditContractService contractService;

    /**
     * 获取授信合同列表
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:grant:contract:list")
    @GetMapping("/list")
    public R<PageResult<CreditContractVo>> list(CreditContractBo bo, PageQuery pageQuery) {
        return R.ok(contractService.selectPageContractList(bo, pageQuery));
    }

    /**
     * 根据合同ID获取详细信息
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:grant:contract:query")
    @GetMapping("/{contractId}")
    public R<CreditContractVo> getInfo(@PathVariable Long contractId) {
        return R.ok(contractService.selectContractById(contractId));
    }

    /**
     * 根据授信申请ID获取合同
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:grant:contract:query")
    @GetMapping("/byApply/{applyId}")
    public R<CreditContractVo> getByApply(@PathVariable Long applyId) {
        return R.ok(contractService.selectContractByApplyId(applyId));
    }

}

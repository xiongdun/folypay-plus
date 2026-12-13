package com.folypay.credit.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.web.core.BaseController;
import com.folypay.credit.domain.bo.RepayRecordBo;
import com.folypay.credit.domain.vo.RepayRecordVo;
import com.folypay.credit.service.IRepayRecordService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 还款流水 信息操作处理
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/repay/record")
public class RepayRecordController extends BaseController {

    private final IRepayRecordService recordService;

    /**
     * 获取还款流水列表
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:repay:record:list")
    @GetMapping("/list")
    public R<PageResult<RepayRecordVo>> list(RepayRecordBo bo, PageQuery pageQuery) {
        return R.ok(recordService.selectPageRecordList(bo, pageQuery));
    }

    /**
     * 根据借据ID查询还款流水
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:repay:record:query")
    @GetMapping("/byLoan/{loanContractId}")
    public R<List<RepayRecordVo>> getByLoan(@PathVariable Long loanContractId) {
        return R.ok(recordService.selectByLoanContractId(loanContractId));
    }

}

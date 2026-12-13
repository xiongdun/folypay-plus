package com.folypay.credit.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.web.core.BaseController;
import com.folypay.credit.domain.bo.RepayScheduleBo;
import com.folypay.credit.domain.vo.RepayScheduleVo;
import com.folypay.credit.service.IRepayScheduleService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * 还款计划 信息操作处理
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/repay/schedule")
public class RepayScheduleController extends BaseController {

    private final IRepayScheduleService scheduleService;

    /**
     * 获取还款计划列表
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:repay:schedule:list")
    @GetMapping("/list")
    public R<PageResult<RepayScheduleVo>> list(RepayScheduleBo bo, PageQuery pageQuery) {
        return R.ok(scheduleService.selectPageScheduleList(bo, pageQuery));
    }

    /**
     * 根据借据ID查询还款计划
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:repay:schedule:query")
    @GetMapping("/byLoan/{loanContractId}")
    public R<List<RepayScheduleVo>> getByLoan(@PathVariable Long loanContractId) {
        return R.ok(scheduleService.selectByLoanContractId(loanContractId));
    }

    /**
     * 逾期判定(计算罚息并标记逾期)
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:repay:schedule:overdue")
    @Log(title = "还款计划逾期", businessType = BusinessType.UPDATE)
    @PostMapping("/overdue/{scheduleId}")
    public R<Void> overdue(@PathVariable Long scheduleId,
                           @RequestParam BigDecimal overdueRate,
                           @RequestParam(required = false) BigDecimal lateFee) {
        scheduleService.overdue(scheduleId, overdueRate, lateFee);
        return R.ok();
    }

}

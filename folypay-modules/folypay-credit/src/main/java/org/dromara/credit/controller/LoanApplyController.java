package org.dromara.credit.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.core.domain.R;
import org.dromara.common.log.annotation.Log;
import org.dromara.common.log.enums.BusinessType;
import org.dromara.common.mybatis.core.page.PageQuery;
import org.dromara.common.redis.annotation.RepeatSubmit;
import org.dromara.common.web.core.BaseController;
import org.dromara.credit.domain.bo.LoanApplyBo;
import org.dromara.credit.domain.vo.LoanApplyVo;
import org.dromara.credit.service.ILoanApplyService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;

/**
 * 用信申请 信息操作处理
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/loan/apply")
public class LoanApplyController extends BaseController {

    private final ILoanApplyService applyService;

    /**
     * 获取用信申请列表
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:loan:apply:list")
    @GetMapping("/list")
    public R<PageResult<LoanApplyVo>> list(LoanApplyBo bo, PageQuery pageQuery) {
        return R.ok(applyService.selectPageApplyList(bo, pageQuery));
    }

    /**
     * 根据申请ID获取详细信息
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:loan:apply:query")
    @GetMapping("/{loanApplyId}")
    public R<LoanApplyVo> getInfo(@PathVariable Long loanApplyId) {
        return R.ok(applyService.selectApplyById(loanApplyId));
    }

    /**
     * 新增用信申请
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:loan:apply:add")
    @Log(title = "用信申请", businessType = BusinessType.INSERT)
    @RepeatSubmit()
    @PostMapping
    public R<Void> add(@Validated @RequestBody LoanApplyBo bo) {
        applyService.insertApply(bo);
        return R.ok();
    }

    /**
     * 修改用信申请
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:loan:apply:edit")
    @Log(title = "用信申请", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping
    public R<Void> edit(@Validated @RequestBody LoanApplyBo bo) {
        applyService.updateApply(bo);
        return R.ok();
    }

    /**
     * 用信审批通过
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:loan:apply:approve")
    @Log(title = "用信审批", businessType = BusinessType.UPDATE)
    @PostMapping("/approve")
    public R<Void> approve(@RequestBody LoanApplyBo bo) {
        applyService.approve(bo);
        return R.ok();
    }

    /**
     * 放款(生成借据与还款计划并占用额度)
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:loan:apply:disburse")
    @Log(title = "用信放款", businessType = BusinessType.UPDATE)
    @PostMapping("/disburse/{loanApplyId}")
    public R<Void> disburse(@PathVariable Long loanApplyId) {
        applyService.disburse(loanApplyId);
        return R.ok();
    }

    /**
     * 删除用信申请
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:loan:apply:remove")
    @Log(title = "用信申请", businessType = BusinessType.DELETE)
    @DeleteMapping("/{loanApplyIds}")
    public R<Void> remove(@PathVariable Long[] loanApplyIds) {
        applyService.deleteApplyByIds(Arrays.asList(loanApplyIds));
        return R.ok();
    }

}

package com.folypay.credit.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.redis.annotation.RepeatSubmit;
import com.folypay.common.web.core.BaseController;
import com.folypay.credit.domain.bo.RepayApplyBo;
import com.folypay.credit.domain.vo.RepayApplyVo;
import com.folypay.credit.service.IRepayApplyService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 还款申请 信息操作处理
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/repay/apply")
public class RepayApplyController extends BaseController {

    private final IRepayApplyService applyService;

    /**
     * 获取还款申请列表
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:repay:apply:list")
    @GetMapping("/list")
    public R<PageResult<RepayApplyVo>> list(RepayApplyBo bo, PageQuery pageQuery) {
        return R.ok(applyService.selectPageApplyList(bo, pageQuery));
    }

    /**
     * 根据申请ID获取详细信息
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:repay:apply:query")
    @GetMapping("/{repayApplyId}")
    public R<RepayApplyVo> getInfo(@PathVariable Long repayApplyId) {
        return R.ok(applyService.selectApplyById(repayApplyId));
    }

    /**
     * 新增还款申请
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:repay:apply:add")
    @Log(title = "还款申请", businessType = BusinessType.INSERT)
    @RepeatSubmit()
    @PostMapping
    public R<Void> add(@Validated @RequestBody RepayApplyBo bo) {
        applyService.insertApply(bo);
        return R.ok();
    }

    /**
     * 扣款(已配置支付通道)
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:repay:apply:deduct")
    @Log(title = "还款扣款", businessType = BusinessType.UPDATE)
    @PostMapping("/deduct/{repayApplyId}")
    public R<Void> deduct(@PathVariable Long repayApplyId) {
        applyService.deduct(repayApplyId);
        return R.ok();
    }

    /**
     * 核销(冲抵计划 + 生成流水 + 恢复额度 + 结清)
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:repay:apply:verify")
    @Log(title = "还款核销", businessType = BusinessType.UPDATE)
    @PostMapping("/verify/{repayApplyId}")
    public R<Void> verify(@PathVariable Long repayApplyId) {
        applyService.verify(repayApplyId);
        return R.ok();
    }

}

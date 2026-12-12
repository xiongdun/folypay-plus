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
import org.dromara.credit.domain.bo.CreditApplyBo;
import org.dromara.credit.domain.vo.CreditApplyVo;
import org.dromara.credit.service.ICreditApplyService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;

/**
 * 授信申请 信息操作处理
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/grant/apply")
public class CreditApplyController extends BaseController {

    private final ICreditApplyService applyService;

    /**
     * 获取授信申请列表
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:grant:apply:list")
    @GetMapping("/list")
    public R<PageResult<CreditApplyVo>> list(CreditApplyBo bo, PageQuery pageQuery) {
        return R.ok(applyService.selectPageApplyList(bo, pageQuery));
    }

    /**
     * 根据申请ID获取详细信息
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:grant:apply:query")
    @GetMapping("/{applyId}")
    public R<CreditApplyVo> getInfo(@PathVariable Long applyId) {
        return R.ok(applyService.selectApplyById(applyId));
    }

    /**
     * 新增授信申请
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:grant:apply:add")
    @Log(title = "授信申请", businessType = BusinessType.INSERT)
    @RepeatSubmit()
    @PostMapping
    public R<Void> add(@Validated @RequestBody CreditApplyBo bo) {
        applyService.insertApply(bo);
        return R.ok();
    }

    /**
     * 修改授信申请
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:grant:apply:edit")
    @Log(title = "授信申请", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping
    public R<Void> edit(@Validated @RequestBody CreditApplyBo bo) {
        applyService.updateApply(bo);
        return R.ok();
    }

    /**
     * 授信审批通过(生成合同并开额度)
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:grant:apply:approve")
    @Log(title = "授信审批", businessType = BusinessType.UPDATE)
    @PostMapping("/approve")
    public R<Void> approve(@RequestBody CreditApplyBo bo) {
        applyService.approve(bo);
        return R.ok();
    }

    /**
     * 授信审批拒绝
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:grant:apply:approve")
    @Log(title = "授信审批", businessType = BusinessType.UPDATE)
    @PostMapping("/reject")
    public R<Void> reject(@RequestBody CreditApplyBo bo) {
        applyService.reject(bo);
        return R.ok();
    }

    /**
     * 删除授信申请
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:grant:apply:remove")
    @Log(title = "授信申请", businessType = BusinessType.DELETE)
    @DeleteMapping("/{applyIds}")
    public R<Void> remove(@PathVariable Long[] applyIds) {
        applyService.deleteApplyByIds(Arrays.asList(applyIds));
        return R.ok();
    }

}

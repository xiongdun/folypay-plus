package org.dromara.credit.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.core.domain.R;
import org.dromara.common.log.annotation.Log;
import org.dromara.common.log.enums.BusinessType;
import org.dromara.common.mybatis.core.page.PageQuery;
import org.dromara.common.web.core.BaseController;
import org.dromara.credit.domain.bo.CreditLineBo;
import org.dromara.credit.domain.vo.CreditLineVo;
import org.dromara.credit.service.ICreditLineService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

/**
 * 额度账户 信息操作处理
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/grant/line")
public class CreditLineController extends BaseController {

    private final ICreditLineService lineService;

    /**
     * 获取额度账户列表
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:grant:line:list")
    @GetMapping("/list")
    public R<PageResult<CreditLineVo>> list(CreditLineBo bo, PageQuery pageQuery) {
        return R.ok(lineService.selectPageLineList(bo, pageQuery));
    }

    /**
     * 根据额度账户ID获取详细信息
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:grant:line:query")
    @GetMapping("/{lineId}")
    public R<CreditLineVo> getInfo(@PathVariable Long lineId) {
        return R.ok(lineService.selectLineById(lineId));
    }

    /**
     * 根据授信合同ID获取额度账户
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:grant:line:query")
    @GetMapping("/byContract/{creditContractId}")
    public R<CreditLineVo> getByContract(@PathVariable Long creditContractId) {
        return R.ok(lineService.selectLineByContractId(creditContractId));
    }

    /**
     * 占用额度
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:grant:line:edit")
    @Log(title = "额度占用", businessType = BusinessType.UPDATE)
    @PostMapping("/occupy")
    public R<Void> occupy(@RequestParam Long lineId, @RequestParam BigDecimal amount,
                          @RequestParam(required = false) String reason,
                          @RequestParam(required = false) String refType,
                          @RequestParam(required = false) String refNo) {
        lineService.occupy(lineId, amount, reason, refType, refNo);
        return R.ok();
    }

    /**
     * 释放额度
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:grant:line:edit")
    @Log(title = "额度释放", businessType = BusinessType.UPDATE)
    @PostMapping("/release")
    public R<Void> release(@RequestParam Long lineId, @RequestParam BigDecimal amount,
                           @RequestParam(required = false) String reason,
                           @RequestParam(required = false) String refType,
                           @RequestParam(required = false) String refNo) {
        lineService.release(lineId, amount, reason, refType, refNo);
        return R.ok();
    }

    /**
     * 冻结额度
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:grant:line:edit")
    @Log(title = "额度冻结", businessType = BusinessType.UPDATE)
    @PutMapping("/freeze/{lineId}")
    public R<Void> freeze(@PathVariable Long lineId, @RequestParam(required = false) String reason) {
        lineService.freeze(lineId, reason);
        return R.ok();
    }

    /**
     * 解冻额度
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:grant:line:edit")
    @Log(title = "额度解冻", businessType = BusinessType.UPDATE)
    @PutMapping("/unfreeze/{lineId}")
    public R<Void> unfreeze(@PathVariable Long lineId, @RequestParam(required = false) String reason) {
        lineService.unfreeze(lineId, reason);
        return R.ok();
    }

}

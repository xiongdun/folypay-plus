package com.folypay.credit.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.excel.utils.ExcelBuilder;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.redis.annotation.RepeatSubmit;
import com.folypay.common.web.core.BaseController;
import com.folypay.credit.domain.bo.CreditCustomerBo;
import com.folypay.credit.domain.vo.CreditCustomerVo;
import com.folypay.credit.service.ICreditCustomerService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

/**
 * 信贷客户 信息操作处理
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/customer")
public class CreditCustomerController extends BaseController {

    private final ICreditCustomerService customerService;

    /**
     * 获取客户列表
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:customer:list")
    @GetMapping("/list")
    public R<PageResult<CreditCustomerVo>> list(CreditCustomerBo bo, PageQuery pageQuery) {
        return R.ok(customerService.selectPageCustomerList(bo, pageQuery));
    }

    /**
     * 导出客户列表
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Log(title = "信贷客户", businessType = BusinessType.EXPORT)
    @SaCheckPermission("credit:customer:export")
    @PostMapping("/export")
    public void export(CreditCustomerBo bo, HttpServletResponse response) {
        List<CreditCustomerVo> list = customerService.selectCustomerList(bo);
        ExcelBuilder.of(list, CreditCustomerVo.class).sheetName("信贷客户").toResponse(response);
    }

    /**
     * 根据客户ID获取详细信息(敏感字段脱敏)
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:customer:query")
    @GetMapping("/{customerId}")
    public R<CreditCustomerVo> getInfo(@PathVariable Long customerId) {
        return R.ok(customerService.selectCustomerById(customerId));
    }

    /**
     * 客户进件
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:customer:add")
    @Log(title = "信贷客户", businessType = BusinessType.INSERT)
    @RepeatSubmit()
    @PostMapping
    public R<Void> add(@Validated @RequestBody CreditCustomerBo bo) {
        customerService.insertCustomer(bo);
        return R.ok();
    }

    /**
     * 修改客户
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:customer:edit")
    @Log(title = "信贷客户", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping
    public R<Void> edit(@Validated @RequestBody CreditCustomerBo bo) {
        customerService.updateCustomer(bo);
        return R.ok();
    }

    /**
     * KYC认证通过
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:customer:edit")
    @Log(title = "信贷客户KYC", businessType = BusinessType.UPDATE)
    @PutMapping("/kyc/success/{customerId}")
    public R<Void> kycSuccess(@PathVariable Long customerId) {
        customerService.kycSuccess(customerId);
        return R.ok();
    }

    /**
     * KYC认证失败
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:customer:edit")
    @Log(title = "信贷客户KYC", businessType = BusinessType.UPDATE)
    @PutMapping("/kyc/fail/{customerId}")
    public R<Void> kycFail(@PathVariable Long customerId) {
        customerService.kycFail(customerId);
        return R.ok();
    }

    /**
     * 删除客户
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:customer:remove")
    @Log(title = "信贷客户", businessType = BusinessType.DELETE)
    @DeleteMapping("/{customerIds}")
    public R<Void> remove(@PathVariable Long[] customerIds) {
        customerService.deleteCustomerByIds(Arrays.asList(customerIds));
        return R.ok();
    }

}

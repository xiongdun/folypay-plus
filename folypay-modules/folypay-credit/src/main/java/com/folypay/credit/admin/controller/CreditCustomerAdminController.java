package com.folypay.credit.admin.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.web.core.BaseController;
import com.folypay.credit.admin.domain.vo.CreditCustomerAdminDetailVo;
import com.folypay.credit.admin.domain.vo.CreditCustomerListItemVo;
import com.folypay.credit.admin.domain.vo.CreditCustomerSensitiveVo;
import com.folypay.credit.admin.service.CreditCustomerAdminService;
import com.folypay.credit.admin.support.CreditAdminActor;
import com.folypay.credit.domain.bo.CreditCustomerBo;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 信贷管理端客户运营只读接口。客户资料只读展示，写操作仍由受控进件流程负责。
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/admin/customer")
public class CreditCustomerAdminController extends BaseController {

    private final CreditCustomerAdminService customerAdminService;

    @SaCheckPermission("credit:customer:list")
    @GetMapping("/list")
    public R<PageResult<CreditCustomerListItemVo>> list(CreditCustomerBo bo, PageQuery pageQuery) {
        return R.ok(customerAdminService.page(bo, pageQuery));
    }

    @SaCheckPermission("credit:customer:query")
    @GetMapping("/{snapshotId}")
    public R<CreditCustomerAdminDetailVo> detail(@PathVariable Long snapshotId) {
        return R.ok(customerAdminService.detail(snapshotId));
    }

    @SaCheckPermission("credit:customer:sensitive")
    @GetMapping("/{snapshotId}/sensitive")
    public R<CreditCustomerSensitiveVo> sensitive(@PathVariable Long snapshotId) {
        return R.ok(customerAdminService.sensitiveDetail(snapshotId, CreditAdminActor.current()));
    }
}

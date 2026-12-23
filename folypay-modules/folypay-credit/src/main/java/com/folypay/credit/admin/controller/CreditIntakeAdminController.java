package com.folypay.credit.admin.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.web.core.BaseController;
import com.folypay.credit.admin.domain.bo.CreditIntakeRecoverBo;
import com.folypay.credit.admin.domain.vo.CreditCommandReceiptVo;
import com.folypay.credit.admin.domain.vo.CreditIntakeDetailVo;
import com.folypay.credit.admin.domain.vo.CreditIntakeRawPayloadVo;
import com.folypay.credit.admin.service.CreditIntakeAdminService;
import com.folypay.credit.admin.support.CreditAdminActor;
import com.folypay.credit.domain.bo.CreditApplyBo;
import com.folypay.credit.domain.vo.CreditApplyVo;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 信贷管理端进件运营接口。
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/admin/intake")
public class CreditIntakeAdminController extends BaseController {

    private final CreditIntakeAdminService intakeAdminService;

    @SaCheckPermission("credit:intake:list")
    @GetMapping("/list")
    public R<PageResult<CreditApplyVo>> list(CreditApplyBo bo, PageQuery pageQuery) {
        return R.ok(intakeAdminService.page(bo, pageQuery));
    }

    @SaCheckPermission("credit:intake:query")
    @GetMapping("/{applyId}")
    public R<CreditIntakeDetailVo> detail(@PathVariable Long applyId) {
        return R.ok(intakeAdminService.detail(applyId));
    }

    @SaCheckPermission("credit:intake:raw")
    @GetMapping("/{applyId}/raw")
    public R<CreditIntakeRawPayloadVo> raw(@PathVariable Long applyId) {
        return R.ok(intakeAdminService.rawPayload(applyId, CreditAdminActor.current()));
    }

    @SaCheckPermission("credit:intake:recover")
    @Log(title = "进件原请求恢复", businessType = BusinessType.UPDATE)
    @PostMapping("/{applyId}/recover")
    public R<CreditCommandReceiptVo> recover(@PathVariable Long applyId,
                                             @Valid @RequestBody CreditIntakeRecoverBo bo) {
        return R.ok(intakeAdminService.recover(applyId, bo, CreditAdminActor.current()));
    }
}

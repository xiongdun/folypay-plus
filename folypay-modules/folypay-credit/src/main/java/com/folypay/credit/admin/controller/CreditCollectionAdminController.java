package com.folypay.credit.admin.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.web.core.BaseController;
import com.folypay.credit.admin.domain.bo.CreditCollectionAssignBo;
import com.folypay.credit.admin.domain.bo.CreditCollectionClaimBo;
import com.folypay.credit.admin.domain.bo.CreditCollectionFollowupBo;
import com.folypay.credit.admin.domain.bo.CreditCollectionQueueQueryBo;
import com.folypay.credit.admin.domain.vo.CreditCollectionAdminDetailVo;
import com.folypay.credit.admin.domain.vo.CreditCollectionAttachmentVo;
import com.folypay.credit.admin.domain.vo.CreditCollectionQueueItemVo;
import com.folypay.credit.admin.domain.vo.CreditCommandReceiptVo;
import com.folypay.credit.admin.service.CreditCollectionAdminService;
import com.folypay.credit.admin.support.CreditAdminActor;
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
 * 信贷管理端催收运营接口。
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/admin/collection")
public class CreditCollectionAdminController extends BaseController {

    private final CreditCollectionAdminService collectionAdminService;

    @SaCheckPermission("credit:collection:list")
    @GetMapping("/queue")
    public R<PageResult<CreditCollectionQueueItemVo>> queue(CreditCollectionQueueQueryBo bo, PageQuery pageQuery) {
        return R.ok(collectionAdminService.queue(bo, pageQuery));
    }

    @SaCheckPermission("credit:collection:list")
    @GetMapping("/list")
    public R<PageResult<CreditCollectionQueueItemVo>> list(CreditCollectionQueueQueryBo bo, PageQuery pageQuery) {
        return R.ok(collectionAdminService.queue(bo, pageQuery));
    }

    @SaCheckPermission("credit:collection:query")
    @GetMapping("/{loanContractId}")
    public R<CreditCollectionAdminDetailVo> detail(@PathVariable Long loanContractId) {
        return R.ok(collectionAdminService.detail(loanContractId));
    }

    @SaCheckPermission("credit:collection:claim")
    @Log(title = "催收案件领取", businessType = BusinessType.UPDATE)
    @PostMapping("/{loanContractId}/claim")
    public R<CreditCommandReceiptVo> claim(@PathVariable Long loanContractId,
                                           @Valid @RequestBody CreditCollectionClaimBo bo) {
        return R.ok(collectionAdminService.claim(loanContractId, bo, CreditAdminActor.current()));
    }

    @SaCheckPermission("credit:collection:assign")
    @Log(title = "催收案件分派", businessType = BusinessType.UPDATE)
    @PostMapping("/{loanContractId}/assign")
    public R<CreditCommandReceiptVo> assign(@PathVariable Long loanContractId,
                                            @Valid @RequestBody CreditCollectionAssignBo bo) {
        return R.ok(collectionAdminService.assign(loanContractId, bo, CreditAdminActor.current()));
    }

    @SaCheckPermission("credit:collection:add")
    @Log(title = "催收人工登记", businessType = BusinessType.INSERT)
    @PostMapping("/{loanContractId}/followup")
    public R<CreditCommandReceiptVo> followup(@PathVariable Long loanContractId,
                                              @Valid @RequestBody CreditCollectionFollowupBo bo) {
        return R.ok(collectionAdminService.followup(loanContractId, bo, CreditAdminActor.current()));
    }

    @SaCheckPermission("credit:collection:attachment")
    @GetMapping("/{loanContractId}/attachments/{recordId}")
    public R<CreditCollectionAttachmentVo> attachment(@PathVariable Long loanContractId,
                                                       @PathVariable Long recordId) {
        return R.ok(collectionAdminService.attachment(loanContractId, recordId, CreditAdminActor.current()));
    }
}

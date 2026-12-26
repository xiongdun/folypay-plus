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
import com.folypay.credit.admin.domain.bo.CreditCollectionPromiseAdminBo;
import com.folypay.credit.admin.domain.bo.CreditCollectionQueueQueryBo;
import com.folypay.credit.admin.domain.vo.CreditCollectionAdminDetailVo;
import com.folypay.credit.admin.domain.vo.CreditCollectionAttachmentVo;
import com.folypay.credit.admin.domain.vo.CreditCollectionQueueItemVo;
import com.folypay.credit.admin.domain.vo.CreditCommandReceiptVo;
import com.folypay.credit.admin.service.CreditCollectionAdminService;
import com.folypay.credit.domain.CollectionRecord;
import com.folypay.credit.domain.CreditCollectionAssignStrategy;
import com.folypay.credit.domain.CreditCollectionAssignment;
import com.folypay.credit.domain.CreditCollectionPromise;
import com.folypay.credit.domain.bo.CreditCollectionAssignStrategyBo;
import com.folypay.credit.domain.bo.CollectionPerformanceQueryBo;
import com.folypay.credit.domain.bo.StructuredCollectionRecordBo;
import com.folypay.credit.domain.vo.CollectionPerformanceDetailVo;
import com.folypay.credit.domain.vo.CollectionPerformanceVo;
import com.folypay.credit.domain.vo.CreditCollectionCaseAssignResultVo;
import com.folypay.credit.service.CreditCollectionCaseService;
import com.folypay.credit.service.CreditCollectionPerformanceService;
import com.folypay.credit.service.CreditCollectionPromiseService;
import com.folypay.credit.service.CreditCollectionStructuredService;
import com.folypay.credit.admin.support.CreditAdminActor;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 信贷管理端催收运营接口。
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/admin/collection")
public class CreditCollectionAdminController extends BaseController {

    private final CreditCollectionAdminService collectionAdminService;
    private final CreditCollectionCaseService collectionCaseService;
    private final CreditCollectionPromiseService promiseService;
    private final CreditCollectionStructuredService structuredService;
    private final CreditCollectionPerformanceService performanceService;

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

    @SaCheckPermission("credit:collection:strategy")
    @GetMapping("/strategy/list")
    public R<List<CreditCollectionAssignStrategy>> strategies() {
        return R.ok(collectionCaseService.listActiveStrategies());
    }

    @SaCheckPermission("credit:collection:strategy")
    @Log(title = "催收分案策略保存", businessType = BusinessType.INSERT)
    @PostMapping("/strategy")
    public R<CreditCollectionAssignStrategy> saveStrategy(@Valid @RequestBody CreditCollectionAssignStrategyBo bo) {
        return R.ok(collectionCaseService.saveStrategy(bo));
    }

    @SaCheckPermission("credit:collection:strategy")
    @Log(title = "催收分案策略启用", businessType = BusinessType.UPDATE)
    @PostMapping("/strategy/{strategyId}/activate")
    public R<CreditCollectionAssignStrategy> activateStrategy(@PathVariable Long strategyId) {
        return R.ok(collectionCaseService.activateStrategy(strategyId));
    }

    @SaCheckPermission("credit:collection:reassign")
    @GetMapping("/ops/case/{caseId}/assignments")
    public R<List<CreditCollectionAssignment>> assignments(@PathVariable Long caseId) {
        return R.ok(collectionCaseService.listAssignments(caseId));
    }

    @SaCheckPermission("credit:collection:reassign")
    @Log(title = "催收案件重分配", businessType = BusinessType.UPDATE)
    @PostMapping("/ops/case/{caseId}/reassign")
    public R<CreditCollectionCaseAssignResultVo> reassign(@PathVariable Long caseId,
                                                          @RequestBody Map<String, Object> body) {
        String owner = body == null ? "" : String.valueOf(body.getOrDefault("preferredOwnerId", ""));
        return R.ok(collectionCaseService.reassign(caseId, owner, CreditAdminActor.current()));
    }

    @SaCheckPermission("credit:collection:promise")
    @GetMapping("/ops/promises")
    public R<List<CreditCollectionPromise>> promises(@RequestParam Long caseId) {
        return R.ok(promiseService.listByCaseId(caseId));
    }

    @SaCheckPermission("credit:collection:promise")
    @Log(title = "催收还款承诺登记", businessType = BusinessType.INSERT)
    @PostMapping("/ops/promises")
    public R<CreditCollectionPromise> createPromise(@RequestBody CreditCollectionPromiseAdminBo bo) {
        return R.ok(promiseService.createPromise(bo.getCaseId(), bo.getLoanContractId(), bo.getCustomerId(),
            bo.getPromiseDate(), bo.getPromiseAmount(), bo.getContactChannel(),
            bo.getCollectorId() == null ? CreditAdminActor.current() : bo.getCollectorId()));
    }

    @SaCheckPermission("credit:collection:promise")
    @Log(title = "催收还款承诺兑现", businessType = BusinessType.UPDATE)
    @PostMapping("/ops/promises/{promiseId}/kept")
    public R<CreditCollectionPromise> markPromiseKept(@PathVariable Long promiseId,
                                                      @RequestBody CreditCollectionPromiseAdminBo bo) {
        return R.ok(promiseService.markKept(promiseId, bo.getRepaidAmount(), bo.getPaidTime()));
    }

    @SaCheckPermission("credit:collection:promise")
    @Log(title = "催收还款承诺取消", businessType = BusinessType.UPDATE)
    @PostMapping("/ops/promises/{promiseId}/cancel")
    public R<CreditCollectionPromise> cancelPromise(@PathVariable Long promiseId,
                                                    @RequestBody CreditCollectionPromiseAdminBo bo) {
        String operator = bo.getOperator() == null ? CreditAdminActor.current() : bo.getOperator();
        return R.ok(promiseService.cancel(promiseId, operator, bo.getReason()));
    }

    @SaCheckPermission("credit:collection:add")
    @Log(title = "结构化催记", businessType = BusinessType.INSERT)
    @PostMapping("/ops/structured-record")
    public R<CollectionRecord> structuredRecord(@Valid @RequestBody StructuredCollectionRecordBo bo) {
        return R.ok(structuredService.record(bo, CreditAdminActor.current()));
    }

    @SaCheckPermission("credit:collection:list")
    @GetMapping("/ops/performance")
    public R<List<CollectionPerformanceVo>> performance(CollectionPerformanceQueryBo bo) {
        return R.ok(performanceService.queryPerformance(bo));
    }

    @SaCheckPermission("credit:collection:list")
    @GetMapping("/ops/performance/drilldown")
    public R<List<CollectionPerformanceDetailVo>> performanceDrilldown(CollectionPerformanceQueryBo bo,
                                                                       @RequestParam String groupKey) {
        return R.ok(performanceService.drillDown(bo, groupKey, CreditAdminActor.current(), false, false));
    }

    @SaCheckPermission("credit:collection:attachment")
    @GetMapping("/{loanContractId}/attachments/{recordId}")
    public R<CreditCollectionAttachmentVo> attachment(@PathVariable Long loanContractId,
                                                       @PathVariable Long recordId) {
        return R.ok(collectionAdminService.attachment(loanContractId, recordId, CreditAdminActor.current()));
    }
}

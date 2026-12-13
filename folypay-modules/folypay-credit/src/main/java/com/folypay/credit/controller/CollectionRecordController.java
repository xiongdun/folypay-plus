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
import com.folypay.credit.domain.bo.CollectionRecordBo;
import com.folypay.credit.domain.vo.CollectionRecordVo;
import com.folypay.credit.service.ICollectionRecordService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 催收记录 信息操作处理
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/collection")
public class CollectionRecordController extends BaseController {

    private final ICollectionRecordService collectionRecordService;

    /**
     * 获取催收记录列表
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:collection:list")
    @GetMapping("/list")
    public R<PageResult<CollectionRecordVo>> list(CollectionRecordBo bo, PageQuery pageQuery) {
        return R.ok(collectionRecordService.selectPageList(bo, pageQuery));
    }

    /**
     * 根据借据ID查询催收时间线
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:collection:query")
    @GetMapping("/byLoan/{loanContractId}")
    public R<List<CollectionRecordVo>> getByLoan(@PathVariable Long loanContractId) {
        return R.ok(collectionRecordService.selectByLoanContractId(loanContractId));
    }

    /**
     * 新增催收记录
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:collection:add")
    @Log(title = "催收记录", businessType = BusinessType.INSERT)
    @RepeatSubmit()
    @PostMapping
    public R<Void> add(@Validated @RequestBody CollectionRecordBo bo) {
        collectionRecordService.insertRecord(bo);
        return R.ok();
    }

}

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
import org.dromara.credit.domain.bo.CollectionRecordBo;
import org.dromara.credit.domain.vo.CollectionRecordVo;
import org.dromara.credit.service.ICollectionRecordService;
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

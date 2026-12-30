package com.folypay.mall.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.web.core.BaseController;
import com.folypay.mall.admin.service.MallCollectionOrderOpsService;
import com.folypay.mall.domain.bo.MallCollectionOrderOpsBo;
import com.folypay.mall.domain.vo.MallCollectionOrderOpsDetailVo;
import com.folypay.mall.domain.vo.MallCollectionOrderOpsVo;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 后台商城全款收款只读运营查询。 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/collection/order")
public class MallCollectionOrderOpsController extends BaseController {

    private final MallCollectionOrderOpsService collectionOpsService;

    @SaCheckPermission("mall:collection:order:list")
    @GetMapping("/list")
    public R<PageResult<MallCollectionOrderOpsVo>> list(MallCollectionOrderOpsBo bo, PageQuery pageQuery) {
        return R.ok(collectionOpsService.queryPage(bo, pageQuery));
    }

    @SaCheckPermission("mall:collection:order:query")
    @GetMapping("/{collectionId}")
    public R<MallCollectionOrderOpsDetailVo> detail(
        @NotNull(message = "收款记录ID不能为空") @PathVariable Long collectionId) {
        return R.ok(collectionOpsService.getDetail(collectionId));
    }
}

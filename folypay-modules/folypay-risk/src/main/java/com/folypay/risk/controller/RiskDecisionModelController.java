package com.folypay.risk.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.web.core.BaseController;
import com.folypay.risk.domain.bo.RiskDecisionModelBo;
import com.folypay.risk.domain.vo.RiskDecisionModelVo;
import com.folypay.risk.service.IRiskDecisionModelService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 风险决策模型调用证据只读管理接口。 */
@Tag(name = "风险决策模型调用证据")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/model/decision")
public class RiskDecisionModelController extends BaseController {
    private final IRiskDecisionModelService decisionModelService;

    /** 分页查询独立模型调用证据。 */
    @Operation(summary = "分页查询模型调用证据")
    @SaCheckPermission("risk:model:list")
    @GetMapping("/list")
    public R<PageResult<RiskDecisionModelVo>> list(RiskDecisionModelBo bo, PageQuery pageQuery) {
        return R.ok(decisionModelService.queryPageList(bo, pageQuery));
    }

    /** 查询单次模型调用证据。 */
    @Operation(summary = "查询单次模型调用证据")
    @SaCheckPermission("risk:model:query")
    @GetMapping("/{decisionModelId}")
    public R<RiskDecisionModelVo> getInfo(@NotNull @PathVariable Long decisionModelId) {
        return R.ok(decisionModelService.queryById(decisionModelId));
    }
}

package com.folypay.risk.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.web.core.BaseController;
import com.folypay.risk.core.variable.VariableQualityBatch;
import com.folypay.risk.core.variable.VariableQualityReport;
import com.folypay.risk.service.VariableQualityReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 变量版本受控质量校验入口，报告与状态仅由计算结果写入。 */
@Tag(name = "变量质量验证")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/variable/quality")
public class RiskVariableQualityController extends BaseController {

    private final VariableQualityReportService reportService;

    /** 对一个变量版本执行离在线一致性、空值、新鲜度、异常值及PSI检查并持久化结果。 */
    @Operation(summary = "执行变量版本质量验证")
    @SaCheckPermission("risk:variable:edit")
    @Log(title = "变量质量验证", businessType = BusinessType.UPDATE)
    @PostMapping("/evaluate")
    public R<VariableQualityReport> evaluate(@RequestBody VariableQualityBatch batch) {
        return R.ok(reportService.evaluateAndAssert(batch));
    }
}

package com.folypay.risk.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.R;
import com.folypay.common.web.core.BaseController;
import com.folypay.risk.domain.bo.RiskVariableCatalogQuery;
import com.folypay.risk.domain.vo.RiskVariableCatalogItemVo;
import com.folypay.risk.domain.vo.RiskVariableRetireImpactVo;
import com.folypay.risk.domain.vo.RiskVariableSimilarHintVo;
import com.folypay.risk.service.RiskVariableCatalogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 风险变量目录检索、相似变量提示与下线影响分析接口。
 */
@Tag(name = "风险变量目录管理")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/variable/catalog")
public class RiskVariableCatalogController extends BaseController {

    private final RiskVariableCatalogService catalogService;

    /** 按名称、口径、来源和标签检索变量目录。 */
    @Operation(summary = "检索变量目录")
    @SaCheckPermission("risk:variable:query")
    @GetMapping("/search")
    public R<List<RiskVariableCatalogItemVo>> search(RiskVariableCatalogQuery query) {
        return R.ok(catalogService.search(query));
    }

    /** 创建相似变量时提示可复用候选及定义。 */
    @Operation(summary = "提示相似变量")
    @SaCheckPermission("risk:variable:query")
    @GetMapping("/similar")
    public R<List<RiskVariableSimilarHintVo>> similar(
        @RequestParam(required = false) String variableName,
        @RequestParam(required = false) String businessDefinition,
        @RequestParam(required = false) String sourceType,
        @RequestParam(required = false) String sourceCode,
        @RequestParam(required = false) String calcLogic,
        @RequestParam(required = false) Integer limit) {
        return R.ok(catalogService.similarHints(variableName, businessDefinition, sourceType, sourceCode,
            calcLogic, limit));
    }

    /** 查询变量版本下线影响清单。 */
    @Operation(summary = "查询变量版本下线影响清单")
    @SaCheckPermission("risk:variable:query")
    @GetMapping("/retire-impact/{variableCode}")
    public R<RiskVariableRetireImpactVo> retireImpact(
        @NotBlank(message = "变量编码不能为空") @PathVariable String variableCode,
        @RequestParam(required = false) String variableVersion) {
        return R.ok(catalogService.retireImpact(variableCode, variableVersion));
    }
}

package com.folypay.risk.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.web.core.BaseController;
import com.folypay.risk.domain.RiskListInstitutionDim;
import com.folypay.risk.domain.RiskListProductDim;
import com.folypay.risk.service.RiskListDimensionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 名单机构与产品维表维护接口。
 */
@Tag(name = "名单机构与产品维表")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/list/dimension")
public class RiskListDimensionController extends BaseController {

    private final RiskListDimensionService dimensionService;

    @Operation(summary = "查询名单机构维度历史")
    @SaCheckPermission(value = {"risk:list:dimension:list", "risk:blacklist:query", "risk:blacklist:list"}, mode = SaMode.OR)
    @GetMapping("/institution/{code}/history")
    public R<List<RiskListInstitutionDim>> institutionHistory(@PathVariable String code) {
        return R.ok(dimensionService.institutionHistory(code));
    }

    @Operation(summary = "保存名单机构维度")
    @SaCheckPermission(value = {"risk:list:dimension:add", "risk:blacklist:import"}, mode = SaMode.OR)
    @Log(title = "名单机构维度", businessType = BusinessType.INSERT)
    @PostMapping("/institution")
    public R<RiskListInstitutionDim> saveInstitution(@RequestBody RiskListInstitutionDim dim) {
        return R.ok(dimensionService.saveInstitution(dim));
    }

    @Operation(summary = "查询名单产品维度历史")
    @SaCheckPermission(value = {"risk:list:dimension:list", "risk:blacklist:query", "risk:blacklist:list"}, mode = SaMode.OR)
    @GetMapping("/product/{code}/history")
    public R<List<RiskListProductDim>> productHistory(@PathVariable String code) {
        return R.ok(dimensionService.productHistory(code));
    }

    @Operation(summary = "保存名单产品维度")
    @SaCheckPermission(value = {"risk:list:dimension:add", "risk:blacklist:import"}, mode = SaMode.OR)
    @Log(title = "名单产品维度", businessType = BusinessType.INSERT)
    @PostMapping("/product")
    public R<RiskListProductDim> saveProduct(@RequestBody RiskListProductDim dim) {
        return R.ok(dimensionService.saveProduct(dim));
    }
}

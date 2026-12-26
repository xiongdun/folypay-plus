package com.folypay.risk.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.web.core.BaseController;
import com.folypay.risk.domain.RiskListInstitutionDim;
import com.folypay.risk.domain.RiskListProductDim;
import com.folypay.risk.service.RiskListDimensionService;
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
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/list/dimension")
public class RiskListDimensionController extends BaseController {

    private final RiskListDimensionService dimensionService;

    @SaCheckPermission("risk:list:dimension:list")
    @GetMapping("/institution/{code}/history")
    public R<List<RiskListInstitutionDim>> institutionHistory(@PathVariable String code) {
        return R.ok(dimensionService.institutionHistory(code));
    }

    @SaCheckPermission("risk:list:dimension:add")
    @Log(title = "名单机构维度", businessType = BusinessType.INSERT)
    @PostMapping("/institution")
    public R<RiskListInstitutionDim> saveInstitution(@RequestBody RiskListInstitutionDim dim) {
        return R.ok(dimensionService.saveInstitution(dim));
    }

    @SaCheckPermission("risk:list:dimension:list")
    @GetMapping("/product/{code}/history")
    public R<List<RiskListProductDim>> productHistory(@PathVariable String code) {
        return R.ok(dimensionService.productHistory(code));
    }

    @SaCheckPermission("risk:list:dimension:add")
    @Log(title = "名单产品维度", businessType = BusinessType.INSERT)
    @PostMapping("/product")
    public R<RiskListProductDim> saveProduct(@RequestBody RiskListProductDim dim) {
        return R.ok(dimensionService.saveProduct(dim));
    }
}

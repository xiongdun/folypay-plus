package com.folypay.mall.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.redis.annotation.RepeatSubmit;
import com.folypay.common.web.core.BaseController;
import com.folypay.mall.domain.bo.StoreEmployeeBo;
import com.folypay.mall.domain.vo.StoreEmployeeVo;
import com.folypay.mall.service.IStoreEmployeeAdminService;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 后台门店员工及门店授权维护。 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/store-employee")
public class StoreEmployeeAdminController extends BaseController {
    private final IStoreEmployeeAdminService employeeService;

    @SaCheckPermission("mall:store:employee:list")
    @GetMapping("/list")
    public R<List<StoreEmployeeVo>> list(@RequestParam(required = false) String username,
                                         @RequestParam(required = false) String employeeName,
                                         @RequestParam(required = false) String status,
                                         @RequestParam(required = false) Long storeId) {
        return R.ok(employeeService.list(username, employeeName, status, storeId));
    }

    @SaCheckPermission("mall:store:employee:query")
    @GetMapping("/{employeeId}")
    public R<StoreEmployeeVo> getInfo(@NotNull @PathVariable Long employeeId) {
        return R.ok(employeeService.detail(employeeId));
    }

    @SaCheckPermission("mall:store:employee:add")
    @Log(title = "门店员工", businessType = BusinessType.INSERT, excludeParamNames = {"password"})
    @RepeatSubmit()
    @PostMapping
    public R<Void> add(@Validated @RequestBody StoreEmployeeBo bo) {
        return toAjax(employeeService.create(bo));
    }

    @SaCheckPermission("mall:store:employee:edit")
    @Log(title = "门店员工", businessType = BusinessType.UPDATE, excludeParamNames = {"password"})
    @RepeatSubmit()
    @PutMapping
    public R<Void> edit(@Validated @RequestBody StoreEmployeeBo bo) {
        return toAjax(employeeService.update(bo));
    }

    /** 停用员工并撤销全部门店授权，保留历史订单的经办人快照。 */
    @SaCheckPermission("mall:store:employee:remove")
    @Log(title = "门店员工", businessType = BusinessType.UPDATE)
    @DeleteMapping("/{employeeIds}")
    public R<Void> disable(@NotEmpty @PathVariable Long[] employeeIds) {
        boolean ok = true;
        for (Long employeeId : employeeIds) ok = employeeService.disable(employeeId) && ok;
        return toAjax(ok);
    }
}

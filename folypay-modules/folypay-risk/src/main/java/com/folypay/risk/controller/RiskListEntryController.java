package com.folypay.risk.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.encrypt.annotation.ApiEncrypt;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.redis.annotation.RepeatSubmit;
import com.folypay.common.web.core.BaseController;
import com.folypay.risk.domain.bo.RiskListEntryBo;
import com.folypay.risk.domain.vo.RiskListEntryVo;
import com.folypay.risk.service.IRiskListEntryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
import org.springframework.web.bind.annotation.RestController;

/** 黑白灰名单版本及敏感对象管理接口。 */
@Tag(name = "风险名单管理")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/list")
public class RiskListEntryController extends BaseController {

    private final IRiskListEntryService listEntryService;

    @Operation(summary = "分页查询名单版本")
    @SaCheckPermission(value = {"risk:list:list", "risk:blacklist:query", "risk:blacklist:list"}, mode = SaMode.OR)
    @GetMapping("/list")
    public R<PageResult<RiskListEntryVo>> list(RiskListEntryBo bo, PageQuery pageQuery) {
        return R.ok(listEntryService.queryPageList(bo, pageQuery));
    }

    @Operation(summary = "查询名单版本详情", description = "无 risk:list:sensitive 权限时对象值按通用字符串策略脱敏")
    @ApiEncrypt(response = true)
    @SaCheckPermission(value = {"risk:list:query", "risk:blacklist:query"}, mode = SaMode.OR)
    @GetMapping("/{entryId}")
    public R<RiskListEntryVo> getInfo(@NotNull @PathVariable Long entryId) {
        return R.ok(listEntryService.queryById(entryId));
    }

    @Operation(summary = "新增名单版本", description = "请求必须使用 encrypt-key 接口加密头")
    @ApiEncrypt
    @SaCheckPermission(value = {"risk:list:add", "risk:blacklist:import"}, mode = SaMode.OR)
    @Log(title = "风险名单版本", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public R<Void> add(@Validated @RequestBody RiskListEntryBo bo) {
        return toAjax(listEntryService.insertByBo(bo));
    }

    @Operation(summary = "修改或追加名单版本", description = "请求必须使用 encrypt-key 接口加密头")
    @ApiEncrypt
    @SaCheckPermission(value = {"risk:list:edit", "risk:blacklist:import"}, mode = SaMode.OR)
    @Log(title = "风险名单版本", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping
    public R<Void> edit(@Validated @RequestBody RiskListEntryBo bo) {
        return toAjax(listEntryService.updateByBo(bo));
    }

    @Operation(summary = "删除名单历史（服务层禁止删除）")
    @SaCheckPermission(value = {"risk:list:remove", "risk:blacklist:import"}, mode = SaMode.OR)
    @Log(title = "风险名单历史", businessType = BusinessType.DELETE)
    @DeleteMapping("/{entryIds}")
    public R<Void> remove(@PathVariable Long[] entryIds) {
        return toAjax(listEntryService.deleteWithValidByIds(java.util.List.of(entryIds), true));
    }
}

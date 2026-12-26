package com.folypay.risk.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.core.validate.AddGroup;
import com.folypay.common.core.validate.EditGroup;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.redis.annotation.RepeatSubmit;
import com.folypay.common.web.core.BaseController;
import com.folypay.risk.domain.bo.RiskYDefBo;
import com.folypay.risk.domain.vo.RiskYDefVo;
import com.folypay.risk.service.IRiskYDefService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 风险Y定义版本管理接口。 */
@Tag(name = "风险Y定义管理")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/model/y-def")
public class RiskYDefController extends BaseController {
    private final IRiskYDefService yDefService;

    /** 分页查询Y定义。 */
    @Operation(summary = "分页查询Y定义")
    @SaCheckPermission(value = {"risk:model:list", "risk:sample:list"}, mode = SaMode.OR)
    @GetMapping("/list")
    public R<PageResult<RiskYDefVo>> list(RiskYDefBo bo, PageQuery pageQuery) {
        return R.ok(yDefService.queryPageList(bo, pageQuery));
    }

    /** 查询Y定义详情。 */
    @Operation(summary = "查询Y定义详情")
    @SaCheckPermission(value = {"risk:model:query", "risk:sample:query"}, mode = SaMode.OR)
    @GetMapping("/{yDefId}")
    public R<RiskYDefVo> getInfo(@NotNull @PathVariable Long yDefId) {
        return R.ok(yDefService.queryById(yDefId));
    }

    /** 登记Y定义草稿。 */
    @Operation(summary = "登记Y定义草稿")
    @SaCheckPermission(value = {"risk:model:add", "risk:sample:label"}, mode = SaMode.OR)
    @Log(title = "风险Y定义", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public R<RiskYDefVo> add(@Validated(AddGroup.class) @RequestBody RiskYDefBo bo) {
        return R.ok(yDefService.insertByBo(bo));
    }

    /** 修改Y定义草稿。 */
    @Operation(summary = "修改Y定义草稿")
    @SaCheckPermission(value = {"risk:model:edit", "risk:sample:label"}, mode = SaMode.OR)
    @Log(title = "风险Y定义", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping
    public R<Void> edit(@Validated({AddGroup.class, EditGroup.class}) @RequestBody RiskYDefBo bo) {
        return toAjax(yDefService.updateByBo(bo));
    }

    /** 发布并冻结Y定义。 */
    @Operation(summary = "发布Y定义")
    @SaCheckPermission(value = {"risk:model:deploy", "risk:sample:label"}, mode = SaMode.OR)
    @Log(title = "风险Y定义发布", businessType = BusinessType.GRANT)
    @RepeatSubmit
    @PutMapping("/{yDefId}/publish")
    public R<RiskYDefVo> publish(@NotNull @PathVariable Long yDefId) {
        return R.ok(yDefService.publish(yDefId));
    }

    /** 删除未被引用的Y定义草稿。 */
    @Operation(summary = "删除未引用的Y定义草稿")
    @SaCheckPermission(value = {"risk:model:remove", "risk:sample:label"}, mode = SaMode.OR)
    @Log(title = "风险Y定义", businessType = BusinessType.DELETE)
    @DeleteMapping("/{yDefIds}")
    public R<Void> remove(@NotEmpty @PathVariable Long[] yDefIds) {
        return toAjax(yDefService.deleteWithValidByIds(List.of(yDefIds), true));
    }
}

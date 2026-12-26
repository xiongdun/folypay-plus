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
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.common.web.core.BaseController;
import com.folypay.risk.domain.bo.RiskAlertActionBo;
import com.folypay.risk.domain.bo.RiskAlertClosureBo;
import com.folypay.risk.domain.bo.RiskAlertBo;
import com.folypay.risk.domain.bo.RiskAlertStatusBo;
import com.folypay.risk.domain.vo.RiskActionVo;
import com.folypay.risk.domain.vo.RiskAlertVo;
import com.folypay.risk.service.RiskAlertClosureService;
import com.folypay.risk.service.RiskAlertService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 贷后预警与风险处置管理接口。 */
@Tag(name = "风险预警与处置管理")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/alert")
public class RiskAlertController extends BaseController {

    private final RiskAlertService alertService;
    private final RiskAlertClosureService closureService;

    @Operation(summary = "分页查询风险预警")
    @SaCheckPermission("risk:alert:list")
    @GetMapping("/list")
    public R<PageResult<RiskAlertVo>> list(RiskAlertBo bo, PageQuery pageQuery) {
        return R.ok(alertService.queryPageList(bo, pageQuery));
    }

    @Operation(summary = "查询预警及状态轨迹")
    @ApiEncrypt(response = true)
    @SaCheckPermission("risk:alert:query")
    @Log(title = "风险预警证据访问", businessType = BusinessType.OTHER)
    @GetMapping("/{alertId}")
    public R<RiskAlertVo> getInfo(@NotNull @PathVariable Long alertId) {
        return R.ok(alertService.queryById(alertId));
    }

    @Operation(summary = "升级、降级或关闭预警")
    @ApiEncrypt(response = true)
    @SaCheckPermission("risk:alert:edit")
    @Log(title = "风险预警状态", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{alertId}/status")
    public R<RiskAlertVo> changeStatus(@NotNull @PathVariable Long alertId,
                                       @Validated @RequestBody RiskAlertStatusBo bo) {
        return R.ok(alertService.changeStatus(alertId, bo));
    }

    @Operation(summary = "创建人工风险处置", description = "请求必须加密，实际命令由服务端按预警快照生成")
    @ApiEncrypt(response = true)
    @SaCheckPermission("risk:alert:action")
    @Log(title = "人工风险处置", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/{alertId}/action")
    public R<RiskActionVo> createAction(@NotNull @PathVariable Long alertId,
                                        @Validated @RequestBody RiskAlertActionBo bo) {
        return R.ok(alertService.createAction(alertId, bo, LoginHelper.getUserId()));
    }

    @Operation(summary = "确认运营告警")
    @ApiEncrypt(response = true)
    @SaCheckPermission(value = {"risk:alert:close", "risk:alert:closure"}, mode = SaMode.OR)
    @Log(title = "风险告警确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{alertId}/closure/confirm")
    public R<RiskAlertVo> confirmAlert(@NotNull @PathVariable Long alertId,
                                       @Validated @RequestBody RiskAlertClosureBo bo) {
        return R.ok(closureService.confirm(alertId, bo, LoginHelper.getUserId(), LoginHelper.getUsername()));
    }

    @Operation(summary = "定位运营告警原因与版本")
    @ApiEncrypt(response = true)
    @SaCheckPermission(value = {"risk:alert:close", "risk:alert:closure"}, mode = SaMode.OR)
    @Log(title = "风险告警定位", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{alertId}/closure/locate")
    public R<RiskAlertVo> locateAlert(@NotNull @PathVariable Long alertId,
                                      @Validated @RequestBody RiskAlertClosureBo bo) {
        return R.ok(closureService.locate(alertId, bo, LoginHelper.getUserId(), LoginHelper.getUsername()));
    }

    @Operation(summary = "记录运营告警处理动作")
    @ApiEncrypt(response = true)
    @SaCheckPermission(value = {"risk:alert:close", "risk:alert:closure"}, mode = SaMode.OR)
    @Log(title = "风险告警处理", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{alertId}/closure/handle")
    public R<RiskAlertVo> handleAlert(@NotNull @PathVariable Long alertId,
                                      @Validated @RequestBody RiskAlertClosureBo bo) {
        return R.ok(closureService.handle(alertId, bo, LoginHelper.getUserId(), LoginHelper.getUsername()));
    }

    @Operation(summary = "运营告警恢复复核")
    @ApiEncrypt(response = true)
    @SaCheckPermission(value = {"risk:alert:close", "risk:alert:closure"}, mode = SaMode.OR)
    @Log(title = "风险告警恢复复核", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{alertId}/closure/recover")
    public R<RiskAlertVo> recoverAlert(@NotNull @PathVariable Long alertId,
                                       @Validated @RequestBody RiskAlertClosureBo bo) {
        return R.ok(closureService.verifyRecovery(alertId, bo, LoginHelper.getUserId(), LoginHelper.getUsername()));
    }

    @Operation(summary = "运营告警复盘记录")
    @ApiEncrypt(response = true)
    @SaCheckPermission(value = {"risk:alert:close", "risk:alert:closure"}, mode = SaMode.OR)
    @Log(title = "风险告警复盘", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{alertId}/closure/review")
    public R<RiskAlertVo> reviewAlert(@NotNull @PathVariable Long alertId,
                                      @Validated @RequestBody RiskAlertClosureBo bo) {
        return R.ok(closureService.review(alertId, bo, LoginHelper.getUserId(), LoginHelper.getUsername()));
    }

    @Operation(summary = "查询预警闭环轨迹")
    @SaCheckPermission("risk:alert:query")
    @GetMapping("/{alertId}/closure")
    public R<RiskAlertVo> closure(@NotNull @PathVariable Long alertId) {
        return R.ok(closureService.queryClosure(alertId));
    }

    @Operation(summary = "查询预警的处置回执轨迹")
    @SaCheckPermission("risk:alert:query")
    @GetMapping("/{alertId}/actions")
    public R<List<RiskActionVo>> listActions(@NotNull @PathVariable Long alertId) {
        return R.ok(alertService.listActions(alertId));
    }

    @Operation(summary = "按原请求号重试风险处置")
    @SaCheckPermission("risk:alert:action")
    @Log(title = "风险处置重试", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/action/{actionRequestId}/retry")
    public R<RiskActionVo> retry(@NotBlank @PathVariable String actionRequestId) {
        return R.ok(alertService.retry(actionRequestId));
    }

    @Operation(summary = "按原请求号对账风险处置")
    @SaCheckPermission("risk:alert:action")
    @Log(title = "风险处置对账", businessType = BusinessType.OTHER)
    @RepeatSubmit
    @PostMapping("/action/{actionRequestId}/reconcile")
    public R<RiskActionVo> reconcile(@NotBlank @PathVariable String actionRequestId) {
        return R.ok(alertService.reconcile(actionRequestId));
    }
}

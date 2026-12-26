package com.folypay.risk.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.encrypt.annotation.ApiEncrypt;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.redis.annotation.RepeatSubmit;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.common.web.core.BaseController;
import com.folypay.risk.domain.bo.RiskInsiderAlertBo;
import com.folypay.risk.domain.bo.RiskInsiderReviewBo;
import com.folypay.risk.domain.vo.RiskInsiderAlertDetailVo;
import com.folypay.risk.domain.vo.RiskInsiderAlertVo;
import com.folypay.risk.domain.vo.RiskInsiderMetricVo;
import com.folypay.risk.service.RiskInsiderMonitoringService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 门店与员工内部勾结风险监控、预警复核及经手指标管理接口。
 */
@Tag(name = "内部勾结风险监控管理")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/insider")
public class RiskInsiderController extends BaseController {

    private final RiskInsiderMonitoringService insiderMonitoringService;

    /** 分页查询内部勾结预警。 */
    @Operation(summary = "分页查询内部勾结风险预警")
    @SaCheckPermission("risk:insider:list")
    @GetMapping("/alert/list")
    public R<PageResult<RiskInsiderAlertVo>> list(RiskInsiderAlertBo bo, PageQuery pageQuery) {
        return R.ok(insiderMonitoringService.queryAlerts(bo, pageQuery));
    }

    /** 查询对比指标与样本清单；无敏感权限时返回脱敏结果。 */
    @Operation(summary = "查询内部勾结风险预警详情")
    @ApiEncrypt(response = true)
    @SaCheckPermission("risk:insider:query")
    @Log(title = "内部勾结预警证据访问", businessType = BusinessType.OTHER)
    @GetMapping("/alert/{alertId}")
    public R<RiskInsiderAlertDetailVo> getInfo(@NotNull @PathVariable Long alertId) {
        return R.ok(insiderMonitoringService.queryAlertDetail(alertId, sensitiveAllowed()));
    }

    /** 认领预警并锁定复核人。 */
    @Operation(summary = "认领内部勾结风险预警")
    @SaCheckPermission("risk:insider:review")
    @Log(title = "内部勾结预警认领", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/alert/{alertId}/claim")
    public R<RiskInsiderAlertVo> claim(@NotNull @PathVariable Long alertId) {
        return R.ok(insiderMonitoringService.claim(alertId, LoginHelper.getUserId(), LoginHelper.getUsername()));
    }

    /** 提交复核结论，确认勾结将影响后续同员工/门店申请。 */
    @Operation(summary = "提交内部勾结风险预警复核结论")
    @ApiEncrypt(response = true)
    @SaCheckPermission("risk:insider:review")
    @Log(title = "内部勾结预警复核", businessType = BusinessType.GRANT)
    @RepeatSubmit
    @PostMapping("/alert/{alertId}/review")
    public R<RiskInsiderAlertDetailVo> review(@NotNull @PathVariable Long alertId,
                                              @Validated @RequestBody RiskInsiderReviewBo bo) {
        return R.ok(insiderMonitoringService.review(alertId, bo, LoginHelper.getUserId(),
            LoginHelper.getUsername(), sensitiveAllowed()));
    }

    /** 查询门店、员工与业务员经手指标。 */
    @Operation(summary = "查询门店与员工经手指标")
    @SaCheckPermission("risk:insider:list")
    @GetMapping("/metrics")
    public R<List<RiskInsiderMetricVo>> metrics(
        @RequestParam(required = false) String subjectType,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {
        return R.ok(insiderMonitoringService.queryMetrics(subjectType, from, to, sensitiveAllowed()));
    }

    private boolean sensitiveAllowed() {
        return LoginHelper.isSuperAdmin() || StpUtil.hasPermission("risk:insider:sensitive");
    }
}

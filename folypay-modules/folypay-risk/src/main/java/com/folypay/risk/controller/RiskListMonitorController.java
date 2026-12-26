package com.folypay.risk.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.web.core.BaseController;
import com.folypay.risk.domain.bo.RiskListMonitorEvaluateBo;
import com.folypay.risk.service.ListMonitorSnapshot;
import com.folypay.risk.service.RiskListExplanation;
import com.folypay.risk.service.RiskListExplanationService;
import com.folypay.risk.service.RiskListMonitorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 名单运营监控指标与单笔动作解释接口。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/list/monitor")
@Tag(name = "风险名单监控与解释")
public class RiskListMonitorController extends BaseController {

    private final RiskListMonitorService monitorService;
    private final RiskListExplanationService explanationService;

    @SaCheckPermission(value = {"risk:list:monitor", "risk:blacklist:query"}, mode = SaMode.OR)
    @Log(title = "名单监控指标评估", businessType = BusinessType.OTHER)
    @Operation(summary = "评估名单覆盖、命中、收益与稳定性监控指标")
    @PostMapping("/snapshot")
    public R<ListMonitorSnapshot> snapshot(@RequestBody RiskListMonitorEvaluateBo bo) {
        return R.ok(monitorService.snapshot(bo.queries(), bo.samples(), bo.baseline(), bo.asOf()));
    }

    @SaCheckPermission(value = {"risk:list:explain", "risk:blacklist:query", "risk:blacklist:score"}, mode = SaMode.OR)
    @Operation(summary = "解释单笔申请因名单触发的动作")
    @GetMapping("/explain")
    public R<RiskListExplanation> explain(@RequestParam String subjectType, @RequestParam String subjectHash,
                                          @RequestParam LocalDateTime decisionTime,
                                          @RequestParam(required = false) String productType,
                                          @RequestParam(defaultValue = "false") boolean currentOverdue,
                                          @RequestParam(defaultValue = "false") boolean confirmedFraud,
                                          @RequestParam(required = false) BigDecimal amount) {
        return R.ok(explanationService.explain(subjectType, subjectHash, decisionTime, productType,
            currentOverdue, confirmedFraud, amount));
    }
}

package com.folypay.risk.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.redis.annotation.RepeatSubmit;
import com.folypay.common.web.core.BaseController;
import com.folypay.risk.domain.bo.AssetQualityQueryBo;
import com.folypay.risk.domain.bo.BatchReplayQueryBo;
import com.folypay.risk.domain.bo.ContributionAnalysisQueryBo;
import com.folypay.risk.domain.bo.CostAttributionQueryBo;
import com.folypay.risk.domain.bo.FunnelDashboardQueryBo;
import com.folypay.risk.domain.bo.MetricDefinitionBo;
import com.folypay.risk.domain.vo.AssetQualityDashboardVo;
import com.folypay.risk.domain.vo.BatchReplayReportVo;
import com.folypay.risk.domain.vo.ExternalCostPanelVo;
import com.folypay.risk.domain.vo.RiskContributionAnalysisVo;
import com.folypay.risk.domain.vo.FunnelDashboardVo;
import com.folypay.risk.domain.vo.MetricDefinitionVo;
import com.folypay.risk.service.AssetQualityMetricsService;
import com.folypay.risk.service.BatchReplayService;
import com.folypay.risk.service.ExternalCostAccountingService;
import com.folypay.risk.service.RiskContributionAnalysisService;
import com.folypay.risk.service.RiskFunnelDashboardService;
import com.folypay.risk.service.RiskMetricDefinitionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 运营监控：业务漏斗看板与版本化指标定义接口。 */
@Tag(name = "风险运营监控")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/operations")
public class RiskOperationsController extends BaseController {

    private final RiskFunnelDashboardService funnelDashboardService;
    private final RiskMetricDefinitionService metricDefinitionService;
    private final AssetQualityMetricsService assetQualityMetricsService;
    private final RiskContributionAnalysisService contributionAnalysisService;
    private final BatchReplayService batchReplayService;
    private final ExternalCostAccountingService externalCostAccountingService;

    @Operation(summary = "查询风控业务漏斗看板")
    @SaCheckPermission(value = {"risk:operations:query", "risk:operations:list", "risk:operations:summary"}, mode = SaMode.OR)
    @GetMapping("/funnel")
    public R<FunnelDashboardVo> funnel(FunnelDashboardQueryBo bo) {
        return R.ok(funnelDashboardService.query(bo));
    }

    @Operation(summary = "查询资产质量与策略效果指标")
    @SaCheckPermission(value = {"risk:operations:query", "risk:operations:list", "risk:operations:summary"}, mode = SaMode.OR)
    @GetMapping("/asset-quality")
    public R<AssetQualityDashboardVo> assetQuality(AssetQualityQueryBo bo) {
        return R.ok(assetQualityMetricsService.query(bo));
    }

    @Operation(summary = "查询规则、名单、模型、变量贡献与重叠冲突")
    @SaCheckPermission(value = {"risk:operations:query", "risk:operations:list", "risk:operations:summary"}, mode = SaMode.OR)
    @GetMapping("/contributions")
    public R<RiskContributionAnalysisVo> contributions(ContributionAnalysisQueryBo bo) {
        return R.ok(contributionAnalysisService.analyze(bo));
    }

    @Operation(summary = "隔离环境历史批量回放")
    @SaCheckPermission(value = {"risk:operations:replay"}, mode = SaMode.OR)
    @Log(title = "历史批量回放", businessType = BusinessType.OTHER)
    @RepeatSubmit
    @PostMapping("/replay/batch")
    public R<BatchReplayReportVo> replayBatch(@RequestBody BatchReplayQueryBo bo) {
        return R.ok(batchReplayService.replay(bo));
    }

    @Operation(summary = "查询外部数据成本归因、预算告警与 ROI")
    @SaCheckPermission(value = {"risk:operations:query", "risk:operations:list", "risk:operations:summary"}, mode = SaMode.OR)
    @GetMapping("/external-cost")
    public R<ExternalCostPanelVo> externalCost(CostAttributionQueryBo bo) {
        return R.ok(externalCostAccountingService.queryCost(bo));
    }

    @Operation(summary = "查询指标定义历史版本")
    @SaCheckPermission(value = {"risk:operations:query", "risk:operations:list", "risk:operations:summary"}, mode = SaMode.OR)
    @GetMapping("/metric-definitions/{metricCode}")
    public R<List<MetricDefinitionVo>> metricVersions(@NotBlank @PathVariable String metricCode) {
        return R.ok(metricDefinitionService.listVersions(metricCode));
    }

    @Operation(summary = "查询全部指标最新口径")
    @SaCheckPermission(value = {"risk:operations:query", "risk:operations:list", "risk:operations:summary"}, mode = SaMode.OR)
    @GetMapping("/metric-definitions")
    public R<List<MetricDefinitionVo>> latestMetrics() {
        return R.ok(metricDefinitionService.listLatest());
    }

    @Operation(summary = "新增指标定义版本")
    @SaCheckPermission(value = {"risk:operations:experiment", "risk:operations:guardrail", "risk:operations:metric"}, mode = SaMode.OR)
    @Log(title = "指标定义版本", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/metric-definitions")
    public R<MetricDefinitionVo> createMetricVersion(@Validated @RequestBody MetricDefinitionBo bo) {
        return R.ok(metricDefinitionService.createVersion(bo));
    }
}

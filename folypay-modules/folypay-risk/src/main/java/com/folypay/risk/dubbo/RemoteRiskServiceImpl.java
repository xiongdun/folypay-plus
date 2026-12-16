package com.folypay.risk.dubbo;

import com.folypay.risk.api.RemoteRiskService;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import com.folypay.risk.api.domain.RemoteRiskEventBo;
import com.folypay.risk.api.domain.RemoteRiskEventReceipt;
import com.folypay.risk.event.RiskEventApplicationService;
import com.folypay.risk.service.DecisionApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 风控服务远程接口实现
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Tag(name = "风险决策Dubbo契约", description = RiskDecisionOpenApiContract.ERROR_CODES)
@Service
@DubboService
@RequiredArgsConstructor
public class RemoteRiskServiceImpl implements RemoteRiskService {

    private final DecisionApplicationService decisionApplicationService;
    private final RiskEventApplicationService riskEventApplicationService;

    /**
     * ping
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Operation(summary = "Dubbo连通性检测", description = "返回 folypay-risk 服务标识，不执行风险决策")
    @Override
    public String ping() {
        return "folypay-risk 风控服务 Dubbo 连通正常";
    }

    @Operation(summary = "执行或恢复风险决策", description = RiskDecisionOpenApiContract.DUBBO_EVALUATE_CALL
        + " 请求示例：" + RiskDecisionOpenApiContract.EVALUATE_REQUEST_EXAMPLE
        + " 响应示例：" + RiskDecisionOpenApiContract.EVALUATE_RESPONSE_EXAMPLE)
    @Override
    public RemoteRiskDecisionVo evaluate(
        @Parameter(description = "完整决策时点快照，sceneCode + requestId 为幂等键", required = true)
        RemoteRiskDecisionBo request) {
        return decisionApplicationService.evaluate(request);
    }

    @Operation(summary = "按原业务键恢复决策结果", description = "不存在时返回 null 并对应 DECISION_NOT_FOUND；"
        + "超时恢复示例：remoteRiskService.getDecision(\"CREDIT\", \"REQ-20261216-0001\")")
    @Override
    public RemoteRiskDecisionVo getDecision(
        @Parameter(description = "决策场景", example = "CREDIT", required = true) String sceneCode,
        @Parameter(description = "原请求流水号", example = "REQ-20261216-0001", required = true) String requestId) {
        return decisionApplicationService.getDecision(sceneCode, requestId);
    }

    @Operation(summary = "批量接收贷后风险事件", description = "返回与输入顺序一致的 ACCEPTED/DUPLICATE/REJECTED 回执；"
        + "请求示例：" + RiskDecisionOpenApiContract.EVENT_BATCH_EXAMPLE)
    @Override
    public List<RemoteRiskEventReceipt> ingestEventBatch(
        @Parameter(description = "事件列表，空列表返回空回执", required = true) List<RemoteRiskEventBo> events) {
        return riskEventApplicationService.ingestBatch(events);
    }

}

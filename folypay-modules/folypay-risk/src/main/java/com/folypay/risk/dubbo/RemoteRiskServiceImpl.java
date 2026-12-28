package com.folypay.risk.dubbo;

import com.folypay.risk.api.RemoteRiskService;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import com.folypay.risk.api.domain.RemoteRiskEventBo;
import com.folypay.risk.api.domain.RemoteRiskEventReceipt;
import com.folypay.risk.api.domain.RemoteRiskSupplementResultVo;
import com.folypay.risk.api.domain.RemoteRiskSupplementSubmitBo;
import com.folypay.risk.event.RiskEventApplicationService;
import com.folypay.risk.service.DecisionApplicationService;
import com.folypay.risk.service.RiskSupplementCommandService;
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
    private final RiskSupplementCommandService supplementCommandService;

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

    @Operation(summary = "异步受理或恢复风险决策", description = RiskDecisionOpenApiContract.DUBBO_EVALUATE_CALL
        + " 受理后立即返回决策编号与处理状态，最终结论通过事件通知或查询获得。"
        + " 请求示例：" + RiskDecisionOpenApiContract.EVALUATE_REQUEST_EXAMPLE
        + " 响应示例：" + RiskDecisionOpenApiContract.EVALUATE_RESPONSE_EXAMPLE)
    @Override
    public RemoteRiskDecisionVo evaluate(
        @Parameter(description = "完整决策时点快照，sceneCode + requestId 为幂等键", required = true)
        RemoteRiskDecisionBo request) {
        return decisionApplicationService.accept(request);
    }

    @Operation(summary = "按原业务键恢复决策结果", description = "不存在时返回 null 并对应 DECISION_NOT_FOUND；"
        + "超时恢复示例：remoteRiskService.getDecision(\"CREDIT\", \"REQ-20261216-0001\")")
    @Override
    public RemoteRiskDecisionVo getDecision(
        @Parameter(description = "决策场景", example = "CREDIT", required = true) String sceneCode,
        @Parameter(description = "原请求流水号", example = "REQ-20261216-0001", required = true) String requestId) {
        return decisionApplicationService.getDecision(sceneCode, requestId);
    }

    @Operation(summary = "客户补件异步受理", description = "关联原补件任务受理材料并异步创建关联重评，立即返回处理中状态")
    @Override
    public RemoteRiskSupplementResultVo submitSupplement(RemoteRiskSupplementSubmitBo request) {
        return supplementCommandService.submitAsync(request);
    }

    @Operation(summary = "客户补件查单", description = "按原决策和请求号读取补件/重评事实,不触发重评")
    @Override
    public RemoteRiskSupplementResultVo getSupplement(String sceneCode, Long decisionId, Long customerId,
                                                       String requestId) {
        return supplementCommandService.get(sceneCode, decisionId, customerId, requestId);
    }

    @Operation(summary = "批量接收贷后风险事件", description = "返回与输入顺序一致的 ACCEPTED/DUPLICATE/REJECTED 回执；"
        + "请求示例：" + RiskDecisionOpenApiContract.EVENT_BATCH_EXAMPLE)
    @Override
    public List<RemoteRiskEventReceipt> ingestEventBatch(
        @Parameter(description = "事件列表，空列表返回空回执", required = true) List<RemoteRiskEventBo> events) {
        return riskEventApplicationService.ingestBatch(events);
    }

}

package com.folypay.risk.api;

import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import com.folypay.risk.api.domain.RemoteRiskEventBo;
import com.folypay.risk.api.domain.RemoteRiskEventReceipt;
import com.folypay.risk.api.domain.RemoteRiskSupplementResultVo;
import com.folypay.risk.api.domain.RemoteRiskSupplementSubmitBo;

import java.util.List;

/**
 * 风控服务远程接口
 *
 * 决策、结果恢复与事件接收的 Dubbo 契约，由 risk 服务的 dubbo 包实现
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface RemoteRiskService {

    /**
     * 服务连通性检测
     *
     * @return 服务标识与状态信息
     */
    String ping();

    /**
     * 执行新决策或按业务幂等键恢复已有决策。
     *
     * @param request 风险决策请求
     * @return 当前处理状态或已有决策结果
     */
    RemoteRiskDecisionVo evaluate(RemoteRiskDecisionBo request);

    /**
     * 按场景和请求流水号查询决策，用于调用超时后的结果恢复。
     *
     * @param sceneCode 决策场景编码
     * @param requestId 请求流水号
     * @return 决策当前状态，不存在时返回 null
     */
    RemoteRiskDecisionVo getDecision(String sceneCode, String requestId);

    /** 关联原补件任务提交材料并执行同一稳定请求号的重评。 */
    RemoteRiskSupplementResultVo submitSupplement(RemoteRiskSupplementSubmitBo request);

    /** 按原决策和补件请求号查询受理/重评事实,不触发提交或重评。 */
    RemoteRiskSupplementResultVo getSupplement(String sceneCode, Long decisionId, Long customerId, String requestId);

    /**
     * 批量接收风险事件并返回与输入顺序一致的逐项回执。
     *
     * @param events 风险事件集合，null 或空集合返回空列表
     * @return 逐项接收回执
     */
    List<RemoteRiskEventReceipt> ingestEventBatch(List<RemoteRiskEventBo> events);

}

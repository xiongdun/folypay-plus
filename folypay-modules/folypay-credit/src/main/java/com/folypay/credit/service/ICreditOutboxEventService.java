package com.folypay.credit.service;

import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditOutboxEvent;
import com.folypay.risk.api.domain.RemoteRiskEventBo;
import com.folypay.risk.api.domain.RemoteRiskEventReceipt;

import java.util.List;
import java.util.Map;

/**
 * 信贷风险决策请求 Outbox 服务。
 *
 * @author xiongdun
 * @since 2026/12/15
 */
public interface ICreditOutboxEventService {

    /**
     * 将固定授信风险请求写入当前进件本地事务。
     *
     * @param apply 已保存的授信申请
     * @param message 本次进件原始报文
     * @return 已持久化的 Outbox 记录
     */
    CreditOutboxEvent enqueueCreditDecision(CreditApply apply, RemoteApplyMessage message);

    /** 加验完成后以新请求号写入关联原决策的重新评估请求。 */
    CreditOutboxEvent enqueueCreditReevaluation(CreditApply apply, RemoteApplyMessage message, String requestId,
                                                Long originalDecisionId, Map<String, Object> verificationEvidence);

    /** 为任意主链路场景写入固定风险决策请求（如用信审批、额度调整）。 */
    CreditOutboxEvent enqueueDecisionRequest(com.folypay.risk.api.domain.RemoteRiskDecisionBo request,
                                             String aggregateType, String aggregateId);

    /** 将贷后风险事件写入调用方的本地事务。 */
    CreditOutboxEvent enqueuePostloanEvent(RemoteRiskEventBo event);

    /** 将分期授信/用信结果回写商城事件写入调用方的本地事务。 */
    CreditOutboxEvent enqueueMallNotify(String eventType, String orderNo, String eventKey, Object payload);

    /** 按主键查询 Outbox。 */
    CreditOutboxEvent queryById(Long outboxId);

    /** 按场景与请求号查询既有决策请求 Outbox。 */
    CreditOutboxEvent queryDecisionRequest(String sceneCode, String requestId);

    /** 查询一个有限批次的待投递及可恢复记录。 */
    List<CreditOutboxEvent> listPending(int batchSize);

    /** 查询一个有限批次的待投递贷后事件。 */
    List<CreditOutboxEvent> listPendingPostloan(int batchSize);

    /** 查询一个有限批次的待投递商城回写事件。 */
    List<CreditOutboxEvent> listPendingMall(int batchSize);

    /** 独立事务标记开始投递，避免远程等待占用进件事务。 */
    void markProcessing(Long outboxId);

    /** 独立事务保存已取得的决策结果，供回写失败恢复。 */
    void saveDecision(Long outboxId, RiskResult result);

    /** 独立事务记录可重试失败。 */
    void markRetry(Long outboxId, String error);

    /** 独立事务记录风险已异步受理，等待事件回写或对账恢复。 */
    void markSubmitted(Long outboxId, Long decisionId);

    /** 独立事务标记决策请求及本地回写均已完成。 */
    void markCompleted(Long outboxId);

    /** 保存逐项事件回执；仅已接收或重复接收可标记成功。 */
    void saveEventReceipt(Long outboxId, RemoteRiskEventReceipt receipt);
}

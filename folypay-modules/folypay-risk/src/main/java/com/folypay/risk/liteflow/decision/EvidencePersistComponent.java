package com.folypay.risk.liteflow.decision;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.core.decision.DecisionContext;
import com.folypay.risk.core.decision.DecisionEvidencePersistence;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.enums.FinalFlag;
import com.folypay.risk.enums.ProcessStatus;
import com.folypay.risk.service.IRiskDecisionService;
import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 先调用证据持久化端口，再以当前尝试号保存业务结果。
 */
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
@LiteflowComponent("evidencePersist")
public class EvidencePersistComponent extends NodeComponent {

    private final DecisionEvidencePersistence evidencePersistence;
    private final IRiskDecisionService decisionService;

    @Override
    public void process() {
        execute(getContextBean(DecisionContext.class));
    }

    /** 在同一本地事务中执行证据与结果保存节点。 */
    public void execute(DecisionContext context) {
        context.beginStage("evidencePersist");
        context.recordStep("evidencePersist");
        RiskDecision decision = context.getDecision();
        decision.setEndTime(LocalDateTime.now());
        decision.setCostTime(context.elapsedMillis());
        evidencePersistence.persist(context);
        if (decisionService.completeAttempt(decision)) {
            return;
        }
        RiskDecision current = decisionService.queryEntityById(decision.getDecisionId());
        if (current != null && (FinalFlag.Y.getCode().equals(current.getFinalFlag())
            || ProcessStatus.SUCCESS.getCode().equals(current.getProcessStatus())
            || ProcessStatus.WAITING_DATA.getCode().equals(current.getProcessStatus()))) {
            return;
        }
        throw new ServiceException("决策结果保存冲突，请按原请求流水号恢复");
    }
}

package com.folypay.risk.core.decision;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.enums.Scene;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * 风险决策请求及场景必要上下文校验。
 */
@Component
public class DecisionRequestValidator {

    @Value("${risk.fraud-scene.online-enabled:true}")
    private boolean fraudSceneOnlineEnabled = true;

    /**
     * 校验可建立业务幂等键和执行决策的最小请求集合。
     *
     * @param request 远程决策请求
     */
    public void validate(RemoteRiskDecisionBo request) {
        if (request == null) {
            throw new ServiceException("风险决策请求不能为空");
        }
        if (StringUtils.isBlank(request.getSceneCode())) {
            throw new ServiceException("决策场景编码不能为空");
        }
        if (!fraudSceneOnlineEnabled && Scene.FRAUD.getCode().equals(request.getSceneCode())) {
            throw new ServiceException("独立FRAUD场景已并入授信策略，已停止在线受理新的FRAUD决策请求");
        }
        if (Arrays.stream(Scene.values()).noneMatch(scene -> scene.getCode().equals(request.getSceneCode()))) {
            throw new ServiceException("不支持的决策场景: " + request.getSceneCode());
        }
        if (StringUtils.isBlank(request.getRequestId())) {
            throw new ServiceException("请求流水号不能为空");
        }
        if (request.getCustomerId() == null) {
            throw new ServiceException("客户ID不能为空");
        }
        if (request.getOccurredAt() == null) {
            throw new ServiceException("决策时点不能为空");
        }
        if (request.getContextSnapshot() == null) {
            throw new ServiceException("决策上下文快照不能为空");
        }
        if (request.getExtensions() == null) {
            throw new ServiceException("决策扩展字段不能为 null");
        }
        validateSceneContext(request);
    }

    private void validateSceneContext(RemoteRiskDecisionBo request) {
        if (Scene.LIMIT_ADJUST.getCode().equals(request.getSceneCode())) {
            validateLimitAdjustContext(request);
        } else if (Scene.POSTLOAN.getCode().equals(request.getSceneCode())) {
            validatePostloanContext(request);
        }
    }

    private void validateLimitAdjustContext(RemoteRiskDecisionBo request) {
        Map<String, Object> snapshot = request.getContextSnapshot();
        boolean hasAccount = StringUtils.isNotBlank(request.getBizNo())
            || firstPresent(snapshot, List.of("contractNo", "contractId", "creditAccountId", "accountNo", "lineId")) != null;
        if (!hasAccount) {
            throw new ServiceException("额度调整决策缺少必要上下文: 合同或额度账户标识");
        }
        Object current = firstPresent(snapshot, List.of("currentAmount", "currentLimit", "currentCreditLimit"));
        Object target = firstPresent(snapshot, List.of("targetAmount", "targetLimit", "targetCreditLimit"));
        if (current == null || target == null) {
            throw new ServiceException("额度调整决策缺少必要上下文: 当前额度与目标额度");
        }
        try {
            new java.math.BigDecimal(current.toString());
            new java.math.BigDecimal(target.toString());
        } catch (NumberFormatException exception) {
            throw new ServiceException("额度调整决策上下文: 当前额度与目标额度必须为数值");
        }
    }

    private void validatePostloanContext(RemoteRiskDecisionBo request) {
        Map<String, Object> snapshot = request.getContextSnapshot();
        boolean hasRiskContext = StringUtils.isNotBlank(request.getBizNo())
            || firstPresent(snapshot, List.of("loanNo", "contractNo", "contractId", "eventType", "triggerType",
                "overdueDays", "loanContractId", "bizNo")) != null;
        if (!hasRiskContext) {
            throw new ServiceException("贷后风险决策缺少必要上下文: 客户借据、事件类型或逾期风险信号");
        }
    }

    private Object firstPresent(Map<String, Object> snapshot, List<String> keys) {
        for (String key : keys) {
            Object value = snapshot.get(key);
            if (value != null && StringUtils.isNotBlank(value.toString())) {
                return value;
            }
        }
        return null;
    }

    /**
     * 校验结果恢复业务键。
     *
     * @param sceneCode 决策场景
     * @param requestId 请求流水号
     */
    public void validateBusinessKey(String sceneCode, String requestId) {
        if (StringUtils.isBlank(sceneCode) || StringUtils.isBlank(requestId)) {
            throw new ServiceException("决策场景和请求流水号不能为空");
        }
    }
}

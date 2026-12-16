package com.folypay.risk.core.decision;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.enums.Scene;
import org.springframework.stereotype.Component;

import java.util.Arrays;

/**
 * 风险决策请求及场景必要上下文校验。
 */
@Component
public class DecisionRequestValidator {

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

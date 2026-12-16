package com.folypay.risk.api;

import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import com.folypay.risk.api.domain.RemoteRiskEventBo;
import com.folypay.risk.api.domain.RemoteRiskEventReceipt;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 风险远程方法签名兼容性测试。
 */
@DisplayName("RemoteRiskService 远程入口契约")
class RemoteRiskServiceContractTest {

    @Test
    @DisplayName("决策执行、业务键查询和批量事件入口签名稳定")
    void shouldExposeDecisionAndEventMethods() throws NoSuchMethodException {
        Method evaluate = RemoteRiskService.class.getMethod("evaluate", RemoteRiskDecisionBo.class);
        Method getDecision = RemoteRiskService.class.getMethod("getDecision", String.class, String.class);
        Method ingest = RemoteRiskService.class.getMethod("ingestEventBatch", List.class);

        assertEquals(RemoteRiskDecisionVo.class, evaluate.getReturnType());
        assertEquals(RemoteRiskDecisionVo.class, getDecision.getReturnType());
        assertEquals(List.class, ingest.getReturnType());
        assertTrue(ingest.getGenericReturnType() instanceof ParameterizedType);
        ParameterizedType returnType = (ParameterizedType) ingest.getGenericReturnType();
        assertEquals(RemoteRiskEventReceipt.class, returnType.getActualTypeArguments()[0]);
        ParameterizedType parameterType = (ParameterizedType) ingest.getGenericParameterTypes()[0];
        assertEquals(RemoteRiskEventBo.class, parameterType.getActualTypeArguments()[0]);
    }
}

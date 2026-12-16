package com.folypay.risk.core.decision;

import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * 风险请求摘要计算，用于识别同一幂等键下的报文冲突。
 */
@Component
@RequiredArgsConstructor
public class DecisionRequestFingerprint {

    private final JsonMapper jsonMapper;

    /**
     * 计算完整远程请求的 SHA-256 摘要。
     *
     * @param request 决策请求
     * @return 十六进制摘要
     */
    public String calculate(RemoteRiskDecisionBo request) {
        String canonicalRequest = jsonMapper.writer()
            .with(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
            .writeValueAsString(request);
        return EncryptUtils.encryptBySha256(canonicalRequest);
    }
}

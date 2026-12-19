package com.folypay.risk.core.model;

import java.util.Map;

/** 一次独立模型调用及其决策证据定位信息。 */
public record ModelInvocationCommand(
    Long decisionId,
    Long nodeRecordId,
    Integer attemptNo,
    Integer callSeq,
    Long modelVersionId,
    Map<String, ?> inputs,
    Long timeoutMillis
) {

    /** 保持管理端和既有调用方使用的无超时构造方式。 */
    public ModelInvocationCommand(Long decisionId, Long nodeRecordId, Integer attemptNo, Integer callSeq,
                                  Long modelVersionId, Map<String, ?> inputs) {
        this(decisionId, nodeRecordId, attemptNo, callSeq, modelVersionId, inputs, null);
    }
}

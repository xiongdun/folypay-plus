package com.folypay.risk.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 关联原风险决策的客户补件提交命令。 */
@Data
public class RemoteRiskSupplementSubmitBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private String requestId;
    private Long decisionId;
    private Long customerId;
    private Long bizId;
    private String bizNo;
    private List<String> itemCodes = new ArrayList<>();
    private Map<String, Object> content = new LinkedHashMap<>();
    private List<RemoteRiskSupplementEvidence> evidences = new ArrayList<>();
}

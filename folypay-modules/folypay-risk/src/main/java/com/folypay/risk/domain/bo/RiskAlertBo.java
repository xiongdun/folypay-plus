package com.folypay.risk.domain.bo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/** 风险预警分页查询对象。 */
@Data
public class RiskAlertBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String alertNo;
    private Long customerId;
    private Long loanContractId;
    private String alertLevel;
    private String alertStatus;
    private String strategyVersion;
    private Map<String, Object> params = new HashMap<>();
}

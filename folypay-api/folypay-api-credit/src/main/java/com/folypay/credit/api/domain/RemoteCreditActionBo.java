package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/** risk 发往 credit 的幂等贷后处置命令。 */
@Data
public class RemoteCreditActionBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    /** 全局处置请求号，查询和重试保持不变 */
    private String actionRequestId;
    /** FREEZE/UNFREEZE/REDUCE_LIMIT/COLLECTION/OBSERVE/MANUAL_CHECK */
    private String actionType;
    private Long alertId;
    private Long customerId;
    private Long creditContractId;
    private Long loanContractId;
    private Long lineId;
    private Long scheduleId;
    /** REDUCE_LIMIT 时为目标总额度，不是变动差额 */
    private BigDecimal amount;
    private String currency;
    private String reason;
    private String collectionType;
    private String collectionContent;
    private Map<String, Object> extensions = new LinkedHashMap<>();
}

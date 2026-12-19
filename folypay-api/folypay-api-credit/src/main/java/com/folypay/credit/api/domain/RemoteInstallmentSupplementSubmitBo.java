package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 当前风险补件项的客户提交命令，与身份验证命令相互独立。 */
@Data
public class RemoteInstallmentSupplementSubmitBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private String requestId;
    private String mallOrderNo;
    private String creditApplyNo;
    private Long customerId;
    private String itemCode;
    private Map<String, Object> content = new LinkedHashMap<>();
    private List<RemoteSupplementEvidence> evidenceRefs = new ArrayList<>();
}

package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 分期合同版本签署命令。 */
@Data
public class RemoteInstallmentContractSignBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private String signRequestId;
    private String mallOrderNo;
    private String creditApplyNo;
    private Long customerId;
    private Long contractId;
    private Integer contractVersion;
    /** 签约凭证的common-oss/resource受控引用。 */
    private String evidenceResourceRef;
    private String evidenceSha256;
}

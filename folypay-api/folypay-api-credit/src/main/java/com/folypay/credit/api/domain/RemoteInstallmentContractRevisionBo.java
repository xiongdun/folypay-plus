package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 已签合同受控修订命令，生成新版本而不覆盖原签署事实。 */
@Data
public class RemoteInstallmentContractRevisionBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private String revisionRequestId;
    private String mallOrderNo;
    private String creditApplyNo;
    private Long customerId;
    private Long contractId;
    /** 当前已签版本。 */
    private Integer contractVersion;
    private String reason;
    /** 可选修订证据；与evidenceSha256成对出现。 */
    private String evidenceResourceRef;
    private String evidenceSha256;
}

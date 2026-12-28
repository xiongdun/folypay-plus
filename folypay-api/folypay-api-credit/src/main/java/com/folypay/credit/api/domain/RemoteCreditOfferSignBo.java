package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 客户本人签署已确认核准方案对应的合同版本。 */
@Data
public class RemoteCreditOfferSignBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private String requestId;
    /** 仅接受 CUSTOMER；调用方须已校验该商城客户会话。 */
    private String actorType;
    private Long customerUserId;
    private String mallOrderNo;
    private String creditApplyNo;
    private Long offerId;
    private Integer offerVersion;
    private Long contractId;
    private Integer contractVersion;
    private String evidenceResourceRef;
    private String evidenceSha256;
    /** 客户已阅读当前合同正文。 */
    private Boolean contractReadConfirmed;
    /** 客户阅读的合同正文 SHA-256。 */
    private String contractContentSha256;
}

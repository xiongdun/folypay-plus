package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 客户本人对当前过期且可重出的方案创建新版本。 */
@Data
public class RemoteCreditOfferRenewBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private String requestId;
    private String actorType;
    private Long customerUserId;
    private String mallOrderNo;
    private String creditApplyNo;
    private Long offerId;
    private Integer offerVersion;
}

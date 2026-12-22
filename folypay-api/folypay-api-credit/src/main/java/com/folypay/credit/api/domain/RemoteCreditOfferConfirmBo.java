package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 客户本人确认当前有效核准方案版本；员工或系统代办不得使用 CUSTOMER 值。 */
@Data
public class RemoteCreditOfferConfirmBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private String requestId;
    /** 仅接受 CUSTOMER；调用方须已校验该商城客户会话。 */
    private String actorType;
    /** 商城登录客户账户ID，不是 credit 内部自然人客户ID。 */
    private Long customerUserId;
    private String mallOrderNo;
    private String creditApplyNo;
    private Long offerId;
    private Integer offerVersion;
}

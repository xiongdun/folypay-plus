package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 版本化授信草稿/正式提交的稳定回执，可用于超时恢复。 */
@Data
public class RemoteCreditVersionVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private Long applyId;
    private String applyNo;
    /** 商城登录客户账户ID。 */
    private Long customerUserId;
    /** credit 内部自然人客户ID，用于既有身份验证和支付接口。 */
    private Long creditCustomerId;
    private String mallOrderNo;
    private Integer version;
    private String requestId;
    /** DRAFT/FROZEN/OFFERED/REJECTED/SUPERSEDED/BLOCKED。 */
    private String status;
    private Boolean duplicated;
    private String message;
}

package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 按申请撤回最新授权的命令。 */
@Data
public class RemoteInstallmentConsentRevokeBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private String requestId;
    private String mallOrderNo;
    private String creditApplyNo;
    private Long customerId;
    private String consentType;
}

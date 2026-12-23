package com.folypay.credit.api.domain;

import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 正式提交并冻结授信申请版本，只对该版本启动一次最终风控。 */
@Data
public class RemoteCreditFormalSubmitBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private String requestId;
    private Long customerUserId;
    private String mallOrderNo;
    private String creditApplyNo;
    /** 必须是商城取回的当前 DRAFT 版本。 */
    private Integer version;
    private RemoteApplyMessage application;
}

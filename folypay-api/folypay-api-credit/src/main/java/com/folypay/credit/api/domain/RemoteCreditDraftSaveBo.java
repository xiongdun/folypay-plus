package com.folypay.credit.api.domain;

import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 更新可编辑授信草稿命令；每次保存形成新的草稿版本，不触发最终风控。 */
@Data
public class RemoteCreditDraftSaveBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private String requestId;
    private Long customerUserId;
    private String mallOrderNo;
    private String creditApplyNo;
    /** 返回的新草稿版本号。 */
    private Integer version;
    private RemoteApplyMessage application;
}

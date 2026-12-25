package com.folypay.credit.api.domain;

import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 版本化授信最新可编辑草稿，用于客户返回页面时恢复已保存资料。 */
@Data
public class RemoteCreditDraftVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private String applyNo;
    private String mallOrderNo;
    private Integer version;
    private String status;
    private RemoteApplyMessage application;
}

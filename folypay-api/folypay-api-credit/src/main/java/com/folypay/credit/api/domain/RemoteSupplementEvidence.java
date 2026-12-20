package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 补件受控文件引用及内容哈希。 */
@Data
public class RemoteSupplementEvidence implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private String evidenceResourceRef;
    private String evidenceSha256;
}

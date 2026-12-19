package com.folypay.risk.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 一项客户补件的受控材料引用与原文摘要。 */
@Data
public class RemoteRiskSupplementEvidence implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private String itemCode;
    private String evidenceResourceRef;
    private String evidenceSha256;
}

package com.folypay.resource.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 客户分期受控影像上传回执，不包含永久URL或文件正文。 */
@Data
public class RemoteInstallmentFile implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private String evidenceResourceRef;
    private String evidenceSha256;
    private String documentHash;
    private String evidenceType;
    private Long size;
}

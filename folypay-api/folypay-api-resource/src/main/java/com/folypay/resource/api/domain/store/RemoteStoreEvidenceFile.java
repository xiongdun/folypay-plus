package com.folypay.resource.api.domain.store;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 门店交付影像受控引用，响应不包含永久地址。 */
@Data
public class RemoteStoreEvidenceFile implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private String resourceRef;
    private String sha256;
    private String evidenceType;
    private Long size;
}

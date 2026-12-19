package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 合同受控引用或短期下载结果，永不返回永久敏感URL。 */
@Data
public class RemoteContractContentVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private Long contractId;
    private Integer contractVersion;
    private String contentResourceRef;
    private String downloadUrl;
    private LocalDateTime expireTime;
}

package com.folypay.mall.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 合同受控资源引用或短期HTTPS下载结果。 */
@Data
public class AppContractContentVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private Long contractId;
    private Integer contractVersion;
    private String contentResourceRef;
    private String downloadUrl;
    private LocalDateTime expireTime;
    private String htmlContent;
    private String contentSha256;
}

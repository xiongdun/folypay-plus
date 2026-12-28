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
    /** 生成的合同 HTML 正文；仅由当前申请人读取，前端以隔离 iframe 展示。 */
    private String htmlContent;
    /** 合同正文 SHA-256；签署时用于确认客户阅读的是当前版本。 */
    private String contentSha256;
}

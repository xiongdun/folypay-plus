package com.folypay.credit.core.identity;

import com.folypay.credit.api.domain.RemoteIdentityOcrFieldVo;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 供应商适配层返回的统一结果，不允许携带原始报文正文。 */
@Data
public class IdentityProviderResult {
    private String status;
    private String providerRequestId;
    private BigDecimal score;
    private List<RemoteIdentityOcrFieldVo> ocrFields = new ArrayList<>();
    private String rawResponseRef;
    private String rawResponseSha256;
    private String failureCode;
    private LocalDateTime expireTime;
}

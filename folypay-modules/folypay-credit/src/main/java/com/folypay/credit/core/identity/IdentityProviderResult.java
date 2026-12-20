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
    /** 本次响应临时使用的一次性托管验证地址，禁止持久化或记录。 */
    private String actionUrl;
    /** 供应商活体最佳帧的加密受控引用，供同证件版本的人脸比对使用。 */
    private String captureResourceRef;
    private String captureSha256;
    /** 供应商已按批准的供应商规则给出最终结论，无需再套用本地数值阈值。 */
    private boolean providerDecided;
    private String failureCode;
    private LocalDateTime expireTime;
}

package com.folypay.credit.api.domain.apply;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 进件报文头
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
public class ApplyHeader implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 请求流水号(幂等键)
     */
    @NotBlank(message = "请求流水号seqNo不能为空")
    private String seqNo;

    /**
     * 合作方请求流水号
     */
    private String partnerReqNo;

    /**
     * 进件渠道(App/Web/API)
     */
    private String channel;

    /**
     * App版本
     */
    private String appVersion;

    /**
     * 请求时间戳
     */
    private LocalDateTime timestamp;

    /**
     * 签名
     */
    private String sign;

}

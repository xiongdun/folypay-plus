package com.folypay.credit.api.domain.apply;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 进件授权信息
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
public class ConsentInfo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 授权类型
     */
    @NotBlank(message = "授权类型不能为空")
    private String consentType;

    /**
     * 告知版本
     */
    private String noticeVersion;

    /**
     * 授权方式(TACIT默示 EXPRESS明示 EXPRESS_WRITTEN明示书面)
     */
    @NotBlank(message = "授权方式不能为空")
    private String consentMethod;

    /**
     * 授权证据(签名/验证码编号等)
     */
    private String evidence;

    /**
     * 授权时间
     */
    private LocalDateTime consentTime;

    /**
     * 授权时IP
     */
    private String ip;

    /**
     * 授权时设备
     */
    private String deviceId;

}

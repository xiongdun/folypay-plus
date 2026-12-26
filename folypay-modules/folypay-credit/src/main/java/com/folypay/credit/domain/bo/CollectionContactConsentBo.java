package com.folypay.credit.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/** 催收触达授权、退订或免打扰登记命令。 */
@Data
public class CollectionContactConsentBo implements Serializable {
    @NotNull(message = "客户ID不能为空")
    private Long customerId;
    @NotBlank(message = "触达渠道不能为空")
    private String channel;
    private String recipient;
    @NotBlank(message = "授权状态不能为空")
    private String consentStatus;
    private String source;
    private LocalDateTime effectiveTime;
    private LocalDateTime expireTime;
    private String remark;
}

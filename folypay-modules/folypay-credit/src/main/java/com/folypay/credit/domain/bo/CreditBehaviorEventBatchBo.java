package com.folypay.credit.domain.bo;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 结构化申请行为事件批量上报。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
@Data
public class CreditBehaviorEventBatchBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 批次号(幂等去重键之一) */
    @NotBlank(message = "批次号不能为空")
    private String batchNo;

    @NotNull(message = "授权记录ID不能为空")
    private Long consentId;

    @NotBlank(message = "会话编号不能为空")
    private String sessionId;

    @NotBlank(message = "来源平台不能为空")
    private String sourcePlatform;

    private String sdkVersion;

    /** 明文设备标识，仅用于服务端哈希，不落库不写日志 */
    private String deviceId;

    /** 明文 IP，仅用于服务端哈希，不落库不写日志 */
    private String ip;

    @Valid
    @NotEmpty(message = "行为事件列表不能为空")
    private List<CreditBehaviorEventItemBo> events = new ArrayList<>();
}

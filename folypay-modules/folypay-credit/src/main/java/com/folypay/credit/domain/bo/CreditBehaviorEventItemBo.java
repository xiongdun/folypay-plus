package com.folypay.credit.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 单条结构化申请行为事件上报。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
@Data
public class CreditBehaviorEventItemBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "事件编号不能为空")
    private String eventNo;

    @NotBlank(message = "事件类型不能为空")
    private String eventType;

    private String pageCode;

    private String fieldCode;

    @NotNull(message = "事件发生时间不能为空")
    private LocalDateTime eventTime;

    /** 客户端原始时钟，便于识别时间篡改；不参与服务端时间判断 */
    private LocalDateTime clientTime;

    /** 脱敏事件属性，敏感字段在服务端会被强制掩码 */
    private Map<String, Object> attributes = new LinkedHashMap<>();
}

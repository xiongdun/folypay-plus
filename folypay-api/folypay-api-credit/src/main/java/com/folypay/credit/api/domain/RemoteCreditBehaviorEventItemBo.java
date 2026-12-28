package com.folypay.credit.api.domain;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 商城客户结构化申请行为单条事件。
 *
 * @author xiongdun
 * @since 2026/12/27
 */
@Data
public class RemoteCreditBehaviorEventItemBo implements Serializable {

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

    private LocalDateTime clientTime;

    private Map<String, Object> attributes = new LinkedHashMap<>();
}

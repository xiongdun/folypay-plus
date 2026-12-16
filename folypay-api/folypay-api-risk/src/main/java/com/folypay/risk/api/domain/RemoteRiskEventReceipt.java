package com.folypay.risk.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 风险事件接收回执
 *
 * @author xiongdun
 * @since 2026/12/15
 */
@Data
public class RemoteRiskEventReceipt implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 全局事件编号
     */
    private String eventId;

    /**
     * 接收状态(ACCEPTED/DUPLICATE/REJECTED)
     */
    private String status;

    /**
     * 是否重复事件，缺省时按非重复事件处理
     */
    private Boolean duplicated = Boolean.FALSE;

    /**
     * 接收结果说明或失败原因
     */
    private String message;

}

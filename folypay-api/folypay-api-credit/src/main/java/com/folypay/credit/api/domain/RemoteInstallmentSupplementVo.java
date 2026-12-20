package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 当前风险补件动作的一项要求及真实截止时间。 */
@Data
public class RemoteInstallmentSupplementVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private String itemCode;
    private LocalDateTime dueTime;
    /** WAITING_SUPPLEMENT等风险实际状态。 */
    private String status;
}

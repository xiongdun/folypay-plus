package com.folypay.mall.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 风险补件事项客户投影;同一补件动作的各itemCode共享真实dueTime。
 *
 * @author xiongdun
 * @since 2026/12/19
 */
@Data
public class AppInstallmentSupplementVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 风险要求的材料或资料类型,如INCOME/IDENTITY */
    private String itemCode;

    /** 风险侧补件截止时间 */
    private LocalDateTime dueTime;

    /** 风险任务真实状态,如WAITING_SUPPLEMENT/TIMEOUT */
    private String status;

    /** 仅用于客户入口到期禁用,不代表风险已拒绝 */
    private Boolean expired;
}

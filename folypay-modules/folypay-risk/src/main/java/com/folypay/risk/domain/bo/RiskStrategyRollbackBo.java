package com.folypay.risk.domain.bo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 通过新增发布记录回滚策略的命令。
 */
@Data
public class RiskStrategyRollbackBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 回滚目标有效版本ID */
    @NotNull(message = "回滚目标版本ID不能为空")
    private Long targetVersionId;
    /** 计划生效时间 */
    private java.time.LocalDateTime effectiveTime;
    /** 回滚原因 */
    @Size(max = 500, message = "回滚原因长度不能超过500")
    private String reason;
}

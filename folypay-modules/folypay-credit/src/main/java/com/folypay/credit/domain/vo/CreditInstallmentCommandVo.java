package com.folypay.credit.domain.vo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 分期客户命令内部查询视图。 */
@Data
@AutoMapper(target = com.folypay.credit.domain.CreditInstallmentCommand.class)
public class CreditInstallmentCommandVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private Long commandId;
    private String requestId;
    private String commandType;
    private Long applyId;
    private String status;
}

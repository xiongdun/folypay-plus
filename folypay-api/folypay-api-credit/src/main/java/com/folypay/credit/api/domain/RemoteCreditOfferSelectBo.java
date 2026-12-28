package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/** 客户在风控核准后选择首付与期数的命令。 */
@Data
public class RemoteCreditOfferSelectBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private String requestId;
    private String actorType;
    private Long customerUserId;
    private String mallOrderNo;
    private String creditApplyNo;
    private BigDecimal downPayment;
    private Integer term;
}

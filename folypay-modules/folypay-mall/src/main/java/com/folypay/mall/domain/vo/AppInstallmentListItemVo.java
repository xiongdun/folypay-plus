package com.folypay.mall.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 我的分期订单列表项;资金状态只取商城订单事实,详细进度进入旅程查询。
 *
 * @author xiongdun
 * @since 2026/12/19
 */
@Data
public class AppInstallmentListItemVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String mallOrderNo;
    private String creditApplyNo;
    private String loanRequestId;
    private String billNo;
    private String orderStatus;
    private BigDecimal totalAmount;
    private BigDecimal downPayment;
    private BigDecimal installmentAmount;
    private Integer installmentTerm;
    private String currency;
    private LocalDateTime createTime;
}

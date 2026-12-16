package com.folypay.risk.domain.vo;

import com.folypay.risk.domain.RiskBehaviorView;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 行为时点视图查询对象。 */
@Data
@AutoMapper(target = RiskBehaviorView.class)
public class RiskBehaviorViewVo implements Serializable {
    private Long behaviorId;
    private Long customerId;
    private Long loanContractId;
    private LocalDateTime asOfTime;
    private Integer eventCount;
    private Integer overdueCount;
    private Integer repaymentCount;
    private Integer collectionCount;
    private String currentOverdueFlag;
    private BigDecimal repaidAmount;
    private BigDecimal behaviorScore;
    private String sourceEventIds;
}

package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** 订单归属客户的借据与还款计划投影。 */
@Data
public class RemoteRepayPlanVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private String billNo;
    /** NOT_DISBURSED或实际借据/用信状态，DISBURSING不映射还款中。 */
    private String loanStatus;
    private String currency;
    private List<RemoteRepayScheduleVo> schedules = new ArrayList<>();
}

package com.folypay.mall.purchase.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/** 员工核验后的到店事实。 */
@Data
public class StoreVisitVo implements Serializable {

    private Long visitId;
    private String processNo;
    private Long customerUserId;
    private Long storeId;
    private Long employeeId;
    private String arrivalMethod;
    private String requestId;
    private LocalDateTime arrivedAt;
}

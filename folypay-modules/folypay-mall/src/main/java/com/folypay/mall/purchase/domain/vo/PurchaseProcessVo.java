package com.folypay.mall.purchase.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/** 客户或员工可见的销售流程摘要。 */
@Data
public class PurchaseProcessVo implements Serializable {

    private Long processId;
    private String processNo;
    private Long customerUserId;
    private String entryType;
    private Long targetStoreId;
    private Long targetGoodsId;
    private String intendedPayType;
    private String lifecycleStatus;
    private String currentStage;
    private Long visitId;
    private Long arrivedStoreId;
    private LocalDateTime arrivedAt;
    private String arrivalMethod;
    private Long currentEmployeeId;
    private String exceptionCode;
    private String closedReason;
    private Long wonOrderId;
    private Integer version;
    private LocalDateTime createTime;
}

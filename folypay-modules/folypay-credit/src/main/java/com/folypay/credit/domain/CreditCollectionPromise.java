package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 催收还款承诺 credit_collection_promise。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_collection_promise")
public class CreditCollectionPromise extends BaseEntity {
    @TableId("promise_id")
    private Long promiseId;
    private String promiseNo;
    private Long caseId;
    private Long loanContractId;
    private Long customerId;
    private LocalDate promiseDate;
    private BigDecimal promiseAmount;
    private String currency;
    private String contactChannel;
    private String promiseStatus;
    private String collectorId;
    private LocalDateTime keptTime;
    private LocalDateTime brokenTime;
    private String remark;
    @TableLogic
    private String delFlag;
}

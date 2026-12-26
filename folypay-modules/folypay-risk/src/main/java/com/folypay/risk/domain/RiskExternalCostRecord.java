package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 外部数据调用成本归因明细 risk_external_cost_record。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_external_cost_record")
public class RiskExternalCostRecord extends BaseEntity {
    @TableId("cost_record_id")
    private Long costRecordId;
    private Long decisionId;
    private Long productId;
    private String channelCode;
    private String strategyNodeId;
    private String nodeCode;
    private String datasourceCode;
    private String billingMode;
    private String requestKey;
    private String cacheHit;
    private String duplicateBlocked;
    private BigDecimal feeAmount;
    private BigDecimal savedAmount;
    private String currency;
    private LocalDateTime callTime;
    @TableLogic
    private String delFlag;
}

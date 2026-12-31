package com.folypay.risk.domain.bo;

import com.folypay.risk.core.postloan.PostloanPolicyDefinition;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 无副作用贷后策略试算输入。 */
@Data
public class PostloanStrategyPreviewBo {
    private Long versionId;
    private String strategyCode;
    private String versionNo = "PREVIEW";
    private String releaseMode = "SHADOW";
    private String productCode = "*";
    private String overdueStage = "ALL";
    private String customerGroup = "*";
    private BigDecimal minBehaviorScore;
    private BigDecimal maxBehaviorScore;
    private LocalDateTime effectiveTime;
    private LocalDateTime expireTime;
    private Integer priority = 100;
    private PostloanPolicyDefinition definition;
    @NotBlank private String eventType;
    @Min(0) @Max(100000) private Integer overdueDays = 0;
    private String eventProductCode = "*";
    private String eventCustomerGroup = "*";
    private BigDecimal behaviorScore;
    private Boolean lostContact = false;
    private LocalDateTime occurredTime;
}

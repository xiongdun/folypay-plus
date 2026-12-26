package com.folypay.risk.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 贷后策略版本创建与提交审批命令。 */
@Data
public class PostloanStrategyVersionBo implements Serializable {
    @NotBlank(message = "策略编码不能为空")
    @Size(max = 64)
    private String strategyCode;
    @Size(max = 128)
    private String strategyName;
    @NotBlank(message = "策略版本号不能为空")
    @Size(max = 32)
    private String versionNo;
    private String releaseMode = "CHAMPION";
    private BigDecimal grayPercentage;
    private String productCode = "*";
    private String overdueStage = "ALL";
    private String customerGroup = "*";
    private BigDecimal minBehaviorScore;
    private BigDecimal maxBehaviorScore;
    @NotBlank(message = "策略定义不能为空")
    private String definitionJson;
    private String submittedBy = "";
    private LocalDateTime effectiveTime;
    private LocalDateTime expireTime;
    private Integer priority = 100;
    @Size(max = 500)
    private String remark;
}

package com.folypay.risk.domain.bo;

import com.folypay.risk.core.postloan.PostloanPolicyDefinition;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 后管创建结构化贷后策略版本命令；操作人由登录会话注入。 */
@Data
public class PostloanStrategyCreateBo {
    @NotBlank @Size(max = 64)
    private String strategyCode;
    @Size(max = 128)
    private String strategyName;
    @NotBlank @Size(max = 32)
    private String versionNo;
    @NotBlank @Pattern(regexp = "CHAMPION|SHADOW|GRAY", message = "发布模式仅支持CHAMPION、SHADOW或GRAY")
    private String releaseMode = "CHAMPION";
    private BigDecimal grayPercentage;
    @Size(max = 64) private String productCode = "*";
    @Size(max = 16) private String overdueStage = "ALL";
    @Size(max = 64) private String customerGroup = "*";
    private BigDecimal minBehaviorScore;
    private BigDecimal maxBehaviorScore;
    @NotNull private PostloanPolicyDefinition definition;
    private LocalDateTime effectiveTime;
    private LocalDateTime expireTime;
    private Integer priority = 100;
    @Size(max = 500) private String remark;
}

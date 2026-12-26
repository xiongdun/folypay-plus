package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 贷后策略影子或灰度评估与冠军的差异证据。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_postloan_strategy_diff")
public class RiskPostloanStrategyDiff extends BaseEntity {
    @TableId("diff_id")
    private Long diffId;
    private String eventId;
    private Long customerId;
    private Long loanContractId;
    private Long championVersionId;
    private Long candidateVersionId;
    private String candidateMode;
    private String appliedFlag;
    private String championResultJson;
    private String candidateResultJson;
    private String diffJson;
    private LocalDateTime occurredTime;
    @TableLogic
    private String delFlag;
}

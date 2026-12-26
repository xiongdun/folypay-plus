package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 版本化贷后策略主记录。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_postloan_strategy")
public class RiskPostloanStrategy extends BaseEntity {
    @TableId("strategy_id")
    private Long strategyId;
    private String strategyCode;
    private String strategyName;
    private String status;
    private Long currentVersionId;
    private String description;
    private String remark;
    @TableLogic
    private String delFlag;
}

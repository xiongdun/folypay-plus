package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 版本化催收分案策略 credit_collection_assign_strategy。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_collection_assign_strategy")
public class CreditCollectionAssignStrategy extends BaseEntity {
    @TableId("strategy_id")
    private Long strategyId;
    private String strategyCode;
    private String strategyName;
    private String versionNo;
    private String conditionJson;
    private String targetOwnerType;
    private String targetQueueCode;
    private String targetOwnerId;
    private Integer maxCapacity;
    private Integer priority;
    private String strategyStatus;
    private LocalDateTime effectiveTime;
    private String remark;
    @TableLogic
    private String delFlag;
}

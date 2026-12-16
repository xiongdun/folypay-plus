package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 风险策略主档 risk_strategy。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_strategy")
public class RiskStrategy extends BaseEntity {

    /** 策略ID */
    @TableId(value = "strategy_id")
    private Long strategyId;
    /** 永久唯一策略编码 */
    private String strategyCode;
    /** 策略名称 */
    private String strategyName;
    /** 适用场景 */
    private String sceneCode;
    /** 策略类型 */
    private String strategyType;
    /** 当前冠军版本 */
    private String currentVersion;
    /** 当前冠军发布ID */
    private Long currentReleaseId;
    /** 负责人用户ID */
    private Long ownerId;
    /** 策略状态 */
    private String strategyStatus;
    /** 策略说明 */
    private String description;
    /** 备注 */
    private String remark;
    /** 删除标志(0存在 1删除) */
    @TableLogic
    private String delFlag;
}

package com.folypay.risk.domain.vo;

import com.folypay.risk.domain.RiskStrategy;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 风险策略主档视图对象。
 */
@Data
@AutoMapper(target = RiskStrategy.class)
public class RiskStrategyVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 策略ID */
    private Long strategyId;
    /** 策略编码 */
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
    /** 创建者 */
    private Long createBy;
    /** 创建时间 */
    private LocalDateTime createTime;
    /** 更新者 */
    private Long updateBy;
    /** 更新时间 */
    private LocalDateTime updateTime;
}

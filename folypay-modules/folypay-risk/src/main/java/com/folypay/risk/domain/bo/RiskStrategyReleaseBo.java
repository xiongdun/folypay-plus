package com.folypay.risk.domain.bo;

import com.folypay.common.core.validate.AddGroup;
import com.folypay.risk.domain.RiskStrategyRelease;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 风险策略发布申请业务对象。
 */
@Data
@AutoMapper(target = RiskStrategyRelease.class, reverseConvertGenerate = false)
public class RiskStrategyReleaseBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 发布ID */
    private Long releaseId;
    /** 发布单号，为空时由系统生成 */
    private String releaseNo;
    /** 策略ID */
    @NotNull(message = "策略ID不能为空", groups = AddGroup.class)
    private Long strategyId;
    /** 目标策略版本ID */
    @NotNull(message = "目标策略版本ID不能为空", groups = AddGroup.class)
    private Long strategyVersionId;
    /** 发布场景 */
    @NotBlank(message = "发布场景不能为空", groups = AddGroup.class)
    private String sceneCode;
    /** 提交人，不能作为审批人 */
    private String submitter;
    /** 所需审批人数(1单审 2双人复核) */
    private Integer requiredApprovals;
    /** 运行模式(ONLINE/SHADOW/GRAY) */
    @NotBlank(message = "运行模式不能为空", groups = AddGroup.class)
    private String releaseMode;
    /** 灰度产品ID */
    private Long productId;
    /** 灰度渠道 */
    private String channel;
    /** 灰度客群 */
    private String customerGroup;
    /** 流量比例(0至100) */
    @DecimalMin(value = "0.00", message = "流量比例不能小于0")
    @DecimalMax(value = "100.00", message = "流量比例不能大于100")
    private BigDecimal trafficRate;
    /** 扩展路由规则(JSON) */
    private String routeRuleJson;
    /** 护栏(JSON)，支持minPassRate、maxErrorRate、maxLatencyMillis */
    private String guardrailJson;
    /** 观察期(天)，与护栏一同固化 */
    private Integer observationDays;
    /** 计划生效时间 */
    private LocalDateTime effectiveTime;
    /** 计划失效时间 */
    private LocalDateTime expireTime;
    /** 发布状态，仅用于查询 */
    private String releaseStatus;
    /** 审批状态，仅用于查询 */
    private String approvalStatus;
    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过500")
    private String remark;
    /** 查询参数 */
    private Map<String, Object> params = new HashMap<>();
}

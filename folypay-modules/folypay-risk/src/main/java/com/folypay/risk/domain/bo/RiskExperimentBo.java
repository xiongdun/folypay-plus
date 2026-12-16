package com.folypay.risk.domain.bo;

import com.folypay.common.core.validate.AddGroup;
import com.folypay.risk.domain.RiskExperiment;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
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
 * 风险策略冠军挑战者实验业务对象。
 */
@Data
@AutoMapper(target = RiskExperiment.class, reverseConvertGenerate = false)
public class RiskExperimentBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 实验ID */
    private Long experimentId;
    /** 唯一实验编码 */
    @NotBlank(message = "实验编码不能为空", groups = AddGroup.class)
    private String experimentCode;
    /** 实验名称 */
    @NotBlank(message = "实验名称不能为空", groups = AddGroup.class)
    private String experimentName;
    /** 实验场景 */
    @NotBlank(message = "实验场景不能为空", groups = AddGroup.class)
    private String sceneCode;
    /** 冠军策略ID */
    @NotNull(message = "冠军策略ID不能为空", groups = AddGroup.class)
    private Long championId;
    /** 冠军版本ID */
    @NotNull(message = "冠军版本ID不能为空", groups = AddGroup.class)
    private Long championVersionId;
    /** 挑战者策略ID */
    @NotNull(message = "挑战者策略ID不能为空", groups = AddGroup.class)
    private Long challengerId;
    /** 挑战者版本ID */
    @NotNull(message = "挑战者版本ID不能为空", groups = AddGroup.class)
    private Long challengerVersionId;
    /** 实验产品ID */
    private Long productId;
    /** 实验渠道 */
    private String channel;
    /** 实验客群 */
    private String customerGroup;
    /** 挑战者流量比例(0至100) */
    @DecimalMin(value = "0.00", message = "流量比例不能小于0")
    @DecimalMax(value = "100.00", message = "流量比例不能大于100")
    private BigDecimal trafficRate;
    /** 实验开始时间 */
    @NotNull(message = "实验开始时间不能为空", groups = AddGroup.class)
    private LocalDateTime startTime;
    /** 实验结束时间 */
    private LocalDateTime endTime;
    /** 观察期(天) */
    @NotNull(message = "观察期不能为空", groups = AddGroup.class)
    @Min(value = 1, message = "观察期至少为1天")
    private Integer observationDays;
    /** 晋级条件(JSON)：minMatureSamples及metrics上下界 */
    @NotBlank(message = "评价口径及晋级条件不能为空", groups = AddGroup.class)
    private String metricDefinitionJson;
    /** 实验护栏(JSON) */
    private String guardrailJson;
    /** 实验状态，仅用于查询 */
    private String experimentStatus;
    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过500")
    private String remark;
    /** 查询参数 */
    private Map<String, Object> params = new HashMap<>();
}

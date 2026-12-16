package com.folypay.risk.domain.bo;

import com.folypay.common.core.validate.AddGroup;
import com.folypay.common.core.validate.EditGroup;
import com.folypay.risk.domain.RiskSample;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/** 风险样本登记业务对象。 */
@Data
@AutoMapper(target = RiskSample.class, reverseConvertGenerate = false)
public class RiskSampleBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 样本ID */
    @NotNull(message = "样本ID不能为空", groups = EditGroup.class)
    private Long sampleId;
    /** 样本编号 */
    @NotBlank(message = "样本编号不能为空", groups = AddGroup.class)
    private String sampleNo;
    /** 来源决策ID */
    private Long decisionId;
    /** 来源风险事件编号 */
    private String sourceEventId;
    /** 来源风险处置ID */
    private Long actionId;
    /** 客户ID */
    @NotNull(message = "客户ID不能为空", groups = AddGroup.class)
    private Long customerId;
    /** 业务类型 */
    private String bizType;
    /** 业务单据ID */
    private Long bizId;
    /** 授信合同ID */
    private Long creditContractId;
    /** 借据ID */
    private Long loanContractId;
    /** 样本类型 */
    private String sampleType;
    /** 观察点 */
    @NotNull(message = "观察点不能为空", groups = AddGroup.class)
    private LocalDateTime observationTime;
    /** 登记时使用的Y定义版本ID */
    @NotNull(message = "Y定义ID不能为空", groups = AddGroup.class)
    private Long yDefId;
    /** 变量集ID */
    private Long variableSetId;
    /** 变量集版本 */
    private String variableSetVersion;
    /** 离线数据版本 */
    private String offlineDataVersion;
    /** 快照URI */
    private String snapshotUri;
    /** 快照SHA-256 */
    private String snapshotHash;
    /** 时点校验状态 */
    private String pointInTimeStatus;
    /** 样本状态，仅用于查询 */
    private String sampleStatus;
    /** 被拒绝申请标志 */
    private String rejectFlag;
    /** 独立拒绝推断口径 */
    private String rejectInferenceMethod;
    /** 样本权重 */
    @DecimalMin(value = "0", inclusive = false, message = "样本权重必须大于0")
    private BigDecimal sampleWeight;
    /** 渠道 */
    private String channel;
    /** 客群 */
    private String customerGroup;
    /** 备注 */
    private String remark;
    /** 查询参数 */
    private Map<String, Object> params = new HashMap<>();
}

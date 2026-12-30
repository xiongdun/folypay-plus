package com.folypay.risk.domain.bo;

import com.folypay.risk.service.FirstBatchCreditAdmissionProvisioningService.CandidateRegistration;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 风险候选资产草稿编排命令，只登记真实开发与训练范围元数据。 */
@Data
public class RiskCandidateProvisionBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 开发负责人用户ID。 */
    @NotNull(message = "候选模型开发负责人不能为空")
    private Long developerId;

    /** 训练样本开始时间。 */
    @NotNull(message = "训练样本开始时间不能为空")
    private LocalDateTime trainingStartTime;

    /** 训练样本结束时间。 */
    @NotNull(message = "训练样本结束时间不能为空")
    private LocalDateTime trainingEndTime;

    /** 训练样本数量。 */
    @NotNull(message = "训练样本数量不能为空")
    @Min(value = 1, message = "训练样本数量必须大于0")
    private Long trainingSampleCount;

    /** 训练范围说明或制品元数据。 */
    private String trainingScope;

    public CandidateRegistration toRegistration() {
        return new CandidateRegistration(developerId, trainingStartTime, trainingEndTime,
            trainingSampleCount, trainingScope);
    }
}

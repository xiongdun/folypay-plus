package com.folypay.risk.domain.bo;

import com.folypay.risk.core.strategy.StrategyRegressionSample;
import com.folypay.risk.service.FirstBatchCreditAdmissionProvisioningService.ModelApproval;
import com.folypay.risk.service.FirstBatchCreditAdmissionProvisioningService.ModelRegistration;
import com.folypay.risk.service.FirstBatchCreditAdmissionProvisioningService.ProvisionCommand;
import com.folypay.risk.service.FirstBatchCreditAdmissionProvisioningService.StrategyApproval;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 首批授信准入资产初始化命令；验证证据、回归样本与审批人均由真实调用方提供。
 */
@Data
public class RiskCreditAdmissionProvisionBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "发布提交人不能为空")
    private String submitter;

    @NotBlank(message = "发布审批人不能为空")
    private String releaseApprover;

    private String releaseApprovalOpinion;

    private LocalDateTime effectiveTime;

    private String guardrailJson;

    private String remark;

    @Valid
    @NotNull(message = "A卡评分卡登记信息不能为空")
    private ModelRegistrationBo modelRegistration;

    @Valid
    @NotNull(message = "A卡评分卡审批信息不能为空")
    private ModelApprovalBo modelApproval;

    @Valid
    @NotNull(message = "A卡独立验证不能为空")
    private RiskModelValidationBo independentValidation;

    @Valid
    @NotNull(message = "策略审批信息不能为空")
    private StrategyApprovalBo strategyApproval;

    @NotEmpty(message = "历史回归样本不能为空")
    @Valid
    private List<StrategyRegressionSample> regressionSamples = new ArrayList<>();

    @NotNull(message = "允许差异率不能为空")
    @DecimalMin(value = "0.0", message = "允许差异率不能小于0")
    @DecimalMax(value = "1.0", message = "允许差异率不能大于1")
    private BigDecimal allowedDifferenceRate;

    /** 反欺诈阶段引用的已批准 FRAUD_SCORECARD 模型版本ID；可为空以复用当前冠军/默认版本。 */
    private Long fraudModelVersionId;

    /**
     * 转换为首批准入编排命令。
     */
    public ProvisionCommand toCommand() {
        return new ProvisionCommand(
            submitter,
            releaseApprover,
            releaseApprovalOpinion,
            effectiveTime,
            guardrailJson,
            new ModelRegistration(
                modelRegistration.getDeveloperId(),
                modelRegistration.getTrainingStartTime(),
                modelRegistration.getTrainingEndTime(),
                modelRegistration.getTrainingSampleCount(),
                modelRegistration.getTrainingScope()),
            new ModelApproval(modelApproval.getApproverId(), modelApproval.getOpinion()),
            independentValidation,
            new StrategyApproval(strategyApproval.getApprover(), strategyApproval.getOpinion()),
            regressionSamples,
            allowedDifferenceRate,
            remark);
    }

    /** A卡评分卡登记信息。 */
    @Data
    public static class ModelRegistrationBo implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        @NotNull(message = "A卡评分卡开发负责人不能为空")
        private Long developerId;

        private LocalDateTime trainingStartTime;

        private LocalDateTime trainingEndTime;

        private Long trainingSampleCount;

        private String trainingScope;
    }

    /** A卡评分卡部署审批信息。 */
    @Data
    public static class ModelApprovalBo implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        @NotNull(message = "A卡评分卡部署批准人不能为空")
        private Long approverId;

        @NotBlank(message = "A卡评分卡部署审批意见不能为空")
        private String opinion;
    }

    /** 策略版本审批信息。 */
    @Data
    public static class StrategyApprovalBo implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        @NotBlank(message = "策略审批人不能为空")
        private String approver;

        @NotBlank(message = "策略审批意见不能为空")
        private String opinion;
    }
}

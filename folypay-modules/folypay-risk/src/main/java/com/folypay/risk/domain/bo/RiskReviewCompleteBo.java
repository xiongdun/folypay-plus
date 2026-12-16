package com.folypay.risk.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 人工复审提交及双人复核命令。
 */
@Data
public class RiskReviewCompleteBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 人工通过或拒绝结论 */
    @NotBlank(message = "人工结论不能为空")
    @Pattern(regexp = "PASS|REJECT", message = "人工结论仅支持PASS或REJECT")
    private String finalResult;

    /** 人工结论或推翻理由码 */
    @NotBlank(message = "理由码不能为空")
    @Size(max = 64, message = "理由码长度不能超过64")
    private String reasonCode;

    /** 复审或独立复核意见 */
    @Size(max = 1000, message = "复审意见长度不能超过1000")
    private String opinion;
}

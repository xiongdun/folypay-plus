package com.folypay.risk.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 内部勾结预警复核提交参数。
 */
@Data
public class RiskInsiderReviewBo implements Serializable {

    /** CONFIRMED 或 DISMISSED。 */
    @NotBlank(message = "复核结论不能为空")
    private String result;

    @Size(max = 1000, message = "复核意见不能超过1000字符")
    private String opinion;
}

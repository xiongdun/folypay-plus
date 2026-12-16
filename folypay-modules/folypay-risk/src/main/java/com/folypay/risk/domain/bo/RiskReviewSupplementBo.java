package com.folypay.risk.domain.bo;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 补件要求或补件材料提交命令。
 */
@Data
public class RiskReviewSupplementBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 补件项目或已提交材料清单 */
    @NotEmpty(message = "补件项目不能为空")
    private List<@Size(max = 128, message = "补件项目长度不能超过128") String> items;

    /** 加密补件材料URI */
    @Size(max = 500, message = "补件材料URI长度不能超过500")
    private String supplementUri;

    /** 补件截止时间，仅要求补件时使用 */
    private LocalDateTime deadline;

    /** 补件要求或材料说明 */
    @Size(max = 1000, message = "补件说明长度不能超过1000")
    private String opinion;
}

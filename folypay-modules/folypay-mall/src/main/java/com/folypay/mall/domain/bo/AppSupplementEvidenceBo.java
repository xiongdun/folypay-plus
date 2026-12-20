package com.folypay.mall.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 一项补件受控材料引用及SHA-256。 */
@Data
public class AppSupplementEvidenceBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "补件材料引用不能为空")
    @Pattern(regexp = "^oss://credit/supplement/[A-Za-z0-9/_\\-.]+$", message = "补件材料必须为受控对象引用")
    private String evidenceResourceRef;

    @NotBlank(message = "补件材料SHA-256不能为空")
    @Pattern(regexp = "^[0-9a-fA-F]{64}$", message = "补件材料SHA-256格式错误")
    private String evidenceSha256;
}

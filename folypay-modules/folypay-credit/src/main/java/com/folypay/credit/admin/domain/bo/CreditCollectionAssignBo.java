package com.folypay.credit.admin.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;

/**
 * 催收主管分派专用命令，目标负责人不可为空。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CreditCollectionAssignBo extends CreditCollectionClaimBo {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "负责人不能为空")
    @Size(max = 128)
    private String ownerId;

    @Size(max = 128)
    private String ownerName;
}

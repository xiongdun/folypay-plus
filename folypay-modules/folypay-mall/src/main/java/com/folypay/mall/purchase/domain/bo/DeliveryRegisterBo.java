package com.folypay.mall.purchase.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/** 员工登记实际交付材料，最终成立还须客户 H5 确认。 */
@Data
public class DeliveryRegisterBo implements Serializable {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64)
    private String requestId;
    @NotBlank(message = "领取凭证不能为空")
    private String pickupCode;
    @NotBlank(message = "领取人不能为空")
    @Size(max = 100)
    private String recipientName;
    @NotEmpty(message = "商品序列号或IMEI不能为空")
    private List<@NotBlank String> itemIdentifiers;
    private List<@NotBlank String> evidenceRefs;
    private String vehicleVin;
    private String emergencyContactName;
    private String emergencyContactPhone;
    private Boolean authorizationConfirmed;
}

package com.folypay.mall.purchase.domain.bo;

import com.folypay.mall.domain.bo.AppOrderCreateBo;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 门店员工从已到店流程发起订单的参数；门店和经办人来自员工会话。
 */
@Data
public class PurchaseOrderCreateBo implements Serializable {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64)
    private String requestId;
    /** FULL 或 INSTALLMENT；兼容旧 CASH_ON_PICKUP 仅表示线下全款。 */
    @NotBlank(message = "付款方式不能为空")
    private String payType;
    private BigDecimal downPayment;
    private Integer installmentTerm;
    private String documentType;
    private String documentNumber;
    @NotBlank(message = "联系人姓名不能为空")
    private String contactName;
    @NotBlank(message = "联系电话不能为空")
    private String contactPhone;
    private String invoiceRfc;
    private String invoiceName;
    private String invoiceTaxRegime;
    private String invoicePostalCode;
    private String userRemark;
    /** 订单约定车辆 VIN；普通商品可为空，车辆交付时按履约配置核验。 */
    @Size(max = 64)
    private String vehicleVin;
    @Valid
    @NotEmpty(message = "购买的商品不能为空")
    private List<AppOrderCreateBo.Item> items;
}

package com.folypay.mall.domain.bo;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 对客下单业务对象
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
public class AppOrderCreateBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 自提门店ID
     */
    @NotNull(message = "自提门店不能为空")
    private Long storeId;

    /**
     * 支付方式(到店付款 CASH_ON_PICKUP / 分期 INSTALLMENT)
     */
    private String payType;

    /**
     * 首付金额(分期支付时必填,含增值税)
     */
    private java.math.BigDecimal downPayment;

    /**
     * 分期期数(分期支付时必填)
     */
    private Integer installmentTerm;

    /**
     * 证件类型(分期支付时必填, INE/CURP/RFC/PASSPORT/NSS)
     */
    private String documentType;

    /**
     * 证件号码(分期支付时必填, 用于授信自然人建档)
     */
    private String documentNumber;

    /**
     * 订单约定车辆VIN(门店代客下单)
     */
    private String vin;

    /**
     * 联系人姓名
     */
    @NotBlank(message = "联系人姓名不能为空")
    private String contactName;

    /**
     * 联系电话
     */
    @NotBlank(message = "联系电话不能为空")
    private String contactPhone;

    /**
     * 是否需要发票(0否 1是)
     */
    private String invoiceRequired;

    /**
     * 发票购方税号
     */
    private String invoiceRfc;

    /**
     * 发票购方名称
     */
    private String invoiceName;

    /**
     * 发票购方税务身份
     */
    private String invoiceTaxRegime;

    /**
     * 发票购方税务地址邮编
     */
    private String invoicePostalCode;

    /**
     * 客户下单留言
     */
    private String userRemark;

    /**
     * 全款收款来源(OFFLINE/ONLINE)
     */
    private String collectionSource;

    /**
     * 购买的商品及数量
     */
    @Valid
    @NotEmpty(message = "购买的商品不能为空")
    private List<Item> items;

    /**
     * 订单中的单个商品
     */
    @Data
    public static class Item implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        /**
         * 商品ID
         */
        @NotNull(message = "商品ID不能为空")
        private Long goodsId;

        /**
         * 购买数量
         */
        @NotNull(message = "购买数量不能为空")
        private Integer quantity;
    }
}

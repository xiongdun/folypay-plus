package com.folypay.credit.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import com.folypay.credit.domain.CreditCustomerAddress;

import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 进件地址信息业务对象 credit_customer_address
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = CreditCustomerAddress.class, reverseConvertGenerate = false)
public class CreditCustomerAddressBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long applyId;
    private Long customerId;
    private String documentType;
    private String documentNumber;
    private String customerName;
    private String addressType;
    private String state;
    private String municipality;
    private String colonia;
    private String street;
    private String numExterior;
    private String numInterior;
    private String postalCode;
    private String reference;
    private Integer yearsAtAddress;
    private String residenceType;

    /**
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();

}

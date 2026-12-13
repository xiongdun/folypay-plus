package org.dromara.credit.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import org.dromara.credit.domain.CreditCustomerDevice;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/**
 * 进件设备/行为信息业务对象 credit_customer_device
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = CreditCustomerDevice.class, reverseConvertGenerate = false)
public class CreditCustomerDeviceBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long applyId;
    private Long customerId;
    private String documentType;
    private String documentNumber;
    private String customerName;
    private String deviceId;
    private String brand;
    private String model;
    private String os;
    private String osVersion;
    private String imei;
    private String idfa;
    private String gaid;
    private String ip;
    private BigDecimal longitude;
    private BigDecimal latitude;
    private String simOperator;
    private String appVersion;
    private String rooted;
    private String emulator;
    private String networkType;

    /**
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();

}

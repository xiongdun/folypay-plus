package com.folypay.mall.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 分期授信结果回写
 *
 * @author xiongdun
 * @since 2026/12/18
 */
@Data
public class RemoteInstallmentCreditResultBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 商城订单编号
     */
    private String orderNo;

    /**
     * 授信申请编号
     */
    private String applyNo;

    /**
     * 授信合同编号
     */
    private String creditContractNo;

    /**
     * 授信结果(APPROVED通过 REJECTED拒绝)
     */
    private String result;

    /**
     * 拒绝原因
     */
    private String rejectReason;

}

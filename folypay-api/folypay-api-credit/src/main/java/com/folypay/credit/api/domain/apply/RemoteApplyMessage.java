package com.folypay.credit.api.domain.apply;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 授信申请进件报文(REST经网关 -> Dubbo 信贷服务)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
public class RemoteApplyMessage implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 报文头(幂等键/渠道/签名)
     */
    @Valid
    @NotNull(message = "报文头不能为空")
    private ApplyHeader header;

    /**
     * 申请要素
     */
    @Valid
    @NotNull(message = "申请要素不能为空")
    private ApplyInfo applyInfo;

    /**
     * 客户基本信息
     */
    @Valid
    @NotNull(message = "客户基本信息不能为空")
    private CustomerBasicInfo customerInfo;

    /**
     * 地址列表(住址/工作地址)
     */
    @Valid
    private List<AddressInfo> addresses;

    /**
     * 工作信息列表
     */
    @Valid
    private List<EmploymentInfo> employments;

    /**
     * 收款账户列表
     */
    @Valid
    private List<BankInfo> banks;

    /**
     * 影像/证件资料列表
     */
    @Valid
    private List<DocumentInfo> documents;

    /**
     * 设备/行为信息
     */
    @Valid
    private DeviceInfo device;

    /**
     * 征信信息(可选, 首期mock)
     */
    @Valid
    private BuroInfo buro;

    /**
     * 联系人列表(推荐人/配偶)
     */
    @Valid
    private List<ContactInfo> contacts;

    /**
     * 担保人列表(aval/obligado solidario/共同借款人)
     */
    @Valid
    private List<GuarantorInfo> guarantors;

    /**
     * 收入与负债列表
     */
    @Valid
    private List<FinanceInfo> finances;

    /**
     * 授权列表
     */
    @Valid
    private List<ConsentInfo> consents;

}

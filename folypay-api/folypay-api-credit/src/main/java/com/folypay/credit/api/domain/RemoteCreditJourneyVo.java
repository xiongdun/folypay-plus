package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 商城客户旅程使用的credit内部投影，不包含原始影像或供应商报文。 */
@Data
public class RemoteCreditJourneyVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private String mallOrderNo;
    private String creditApplyNo;
    /** 商城登录客户ID，用于与调用方登录上下文校验归属。 */
    private Long customerId;
    /** 信贷内部自然人客户ID，用于影像证据目录前缀。 */
    private Long creditCustomerId;
    private String processStatus;
    private String bizStatus;
    private String riskStatus;
    private String kycStatus;
    /** IDENTITY/RISK/PLAN/CONTRACT/COMPLETED/REJECTED。 */
    private String currentStep;
    private List<String> allowedActions = new ArrayList<>();
    private List<String> requiredVerificationTypes = new ArrayList<>();
    private List<RemoteIdentityVerificationVo> verifications = new ArrayList<>();
    /** 当前风险决策要求的补件；非补件或旧决策不匹配时为空。 */
    private List<RemoteInstallmentSupplementVo> requiredSupplements = new ArrayList<>();
    private String planId;
    private Integer planVersion;
    private String planStatus;
    private List<RemoteInstallmentPlanVo> availablePlans = new ArrayList<>();
    private Long contractId;
    private Integer contractVersion;
    private String contractStatus;
    /** 仅受控oss://引用，不是永久下载地址。 */
    private String contentResourceRef;
    private String evidenceResourceRef;
    private String evidenceSha256;
    private LocalDateTime signedTime;
    private Integer version;
    private LocalDateTime queryTime;
}

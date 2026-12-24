package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 商城流程查询版本化授信当前方案、确认、签署、合同和额度的只读状态。 */
@Data
public class RemoteCreditGrantStateVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private Long applyId;
    private String applyNo;
    private Long customerUserId;
    private Long creditCustomerId;
    private String mallOrderNo;
    private Integer latestVersion;
    private String latestVersionStatus;
    private Integer activeVersion;
    private String activeVersionStatus;
    private String riskStatus;
    private String riskResult;
    private Boolean riskFinal;
    private Long offerId;
    private String offerStatus;
    private RemoteInstallmentPlanVo plan;
    private Boolean accepted;
    private LocalDateTime acceptedTime;
    private Boolean signed;
    private LocalDateTime signedTime;
    private Long contractId;
    private String contractNo;
    private Integer contractVersion;
    private String contractStatus;
    private String contractProcessStatus;
    private Boolean contractEffective;
    private Long lineId;
    private String lineStatus;
    private BigDecimal lineTotalAmount;
    private BigDecimal lineAvailableAmount;
    /** IDENTITY/CONFIRM/SIGN/DOWN_PAYMENT/DELIVERY，仅作导航提示。 */
    private String nextStep;
    /** 正式提交前必须有效的授权类型，由信贷侧配置提供。 */
    private String requiredConsentType;
}

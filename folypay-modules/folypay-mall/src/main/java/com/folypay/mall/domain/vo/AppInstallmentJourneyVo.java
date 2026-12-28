package com.folypay.mall.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 服务端驱动的客户分期旅程投影
 *
 * @author xiongdun
 * @since 2026/12/19
 */
@Data
public class AppInstallmentJourneyVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String mallOrderNo;
    /** 订单来源，STORE_ASSISTED 表示门店代客订单 */
    private String source;
    /** 关联销售流程编号;非空时该订单应使用版本化授信或流程详情入口 */
    private String processNo;
    private String creditApplyNo;
    private String loanRequestId;
    private String billNo;
    private String orderStatus;
    private String processStatus;
    private String bizStatus;
    private String riskStatus;
    private String kycStatus;
    /** AVAILABLE/DEGRADED/PURCHASE_FLOW;DEGRADED时currentStep为UNKNOWN */
    private String creditAvailability;
    private String currentStep;
    /** 分期申请八阶段展示位置；不参与办理动作或路由，无法确认时为null。 */
    private String progressStage;
    private List<String> allowedActions = new ArrayList<>();
    private List<String> requiredVerificationTypes = new ArrayList<>();
    private List<AppInstallmentSupplementVo> requiredSupplements = new ArrayList<>();
    private List<AppIdentityVerificationVo> verifications = new ArrayList<>();
    private String planId;
    private Integer planVersion;
    private String planStatus;
    private List<AppInstallmentPlanVo> availablePlans = new ArrayList<>();
    private Long contractId;
    private Integer contractVersion;
    private String contractStatus;
    /** 合同受控oss://引用,不是永久下载地址。 */
    private String contentResourceRef;
    /** 签约证据受控引用及其SHA-256来源均来自credit签署事实。 */
    private String evidenceResourceRef;
    private String evidenceSha256;
    private LocalDateTime signedTime;
    private String submissionRequestId;
    private String submissionStatus;
    /** 首付状态与交付状态分离，仅最终渠道成功可作为交付门禁证据。 */
    private String downPaymentStatus;
    private java.math.BigDecimal downPaymentAmount;
    private String downPaymentPaymentNo;
    private String downPaymentChannel;
    private LocalDateTime downPaymentPaidTime;
    private java.math.BigDecimal downPaymentReceiptAmount;
    private Long version;
    private LocalDateTime queriedAt;
}

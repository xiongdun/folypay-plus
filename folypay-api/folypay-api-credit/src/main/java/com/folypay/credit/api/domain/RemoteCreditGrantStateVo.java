package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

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
    /** 风控处理状态(PENDING/PROCESSING/SUCCESS/FAIL)，与业务风险结果分离。 */
    private String riskProcessStatus;
    /** 人工复审/补件任务状态，仅返回客户可读状态。 */
    private String reviewStatus;
    /** 当前补件项目编码，仅来自原风险决策的只读投影。 */
    private List<String> supplementItems = new ArrayList<>();
    /** 当前补件要求截止时间。 */
    private LocalDateTime supplementDeadline;
    /** 复审任务处理或补件截止时间。 */
    private LocalDateTime dueTime;
    private Long offerId;
    /** 当前核准方案自身版本；重出方案递增，不等同于来源申请版本。 */
    private Integer offerVersion;
    private String offerStatus;
    private RemoteInstallmentPlanVo plan;
    /** 本次服务端判断使用的绝对时间。 */
    private OffsetDateTime serverTime;
    /** 当前方案在服务端是否仍允许客户确认。 */
    private Boolean canConfirm;
    /** 当前过期方案是否允许客户本人幂等重出新版本。 */
    private Boolean canRenew;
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

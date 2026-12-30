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
    /** 客户已保存资料草稿或正式版本。 */
    private Boolean profileSaved;
    /** 首次冻结/提交时间。 */
    private LocalDateTime submittedTime;
    /** 首次冻结/提交时间的绝对时刻，消除跨服务时区差。 */
    private OffsetDateTime submittedAt;
    /** 当前方案生成时间。 */
    private LocalDateTime offerTime;
    /** 当前方案生成/选择时间的绝对时刻，按方案记录时区解释。 */
    private OffsetDateTime offerAt;
    /** 风控最终通过时间。 */
    private LocalDateTime riskPassedTime;
    /** 风控最终通过时间的绝对时刻。 */
    private OffsetDateTime riskPassedAt;
    /** 电子合同签署时间的绝对时刻。 */
    private OffsetDateTime signedAt;
    /** 客户身份资料 CURP 后四位，仅用于门店核销核对。 */
    private String curpLast4;
    /** 车价（含税）。 */
    private BigDecimal goodsPrice;
    /** 产品最低/最高分期金额。 */
    private BigDecimal minApplyAmount;
    private BigDecimal maxApplyAmount;
    /** 产品允许期数范围。 */
    private Integer minTerm;
    private Integer maxTerm;
    /** 当前是否允许客户选择首付与期数。 */
    private Boolean canSelectPlan;
    /** 门店代客分期订单在客户选定首付与期数前必须为 true，此时不能确认方案。 */
    private Boolean planSelectionRequired;
    /** 车型最低首付金额（由商城按商品配置补充）。 */
    private java.math.BigDecimal minDownPayment;
    /** 商城订单当前状态，仅用于 H5 放款与还款展示导航。 */
    private String orderStatus;
}

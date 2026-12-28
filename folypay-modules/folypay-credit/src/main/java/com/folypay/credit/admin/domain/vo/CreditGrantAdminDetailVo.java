package com.folypay.credit.admin.domain.vo;

import com.folypay.credit.domain.vo.ApproveLogVo;
import com.folypay.credit.domain.vo.CreditApplyVo;
import com.folypay.credit.domain.vo.CreditContractVo;
import com.folypay.credit.domain.vo.CreditLineVo;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 授信申请全景详情：双状态、风险摘要、合同/额度、审批记录、商城摘要及人工推翻复核。
 */
@Data
public class CreditGrantAdminDetailVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private CreditApplyVo apply;

    private String applyVersion;

    /** 当前方案有效状态；风控成功但方案过期时仍可为 EXPIRED。 */
    private String currentOfferStatus;

    private Integer currentOfferVersion;

    private OffsetDateTime currentOfferDeadline;

    private Boolean currentOfferCanRenew;

    private OffsetDateTime serverTime;

    private CreditContractVo contract;

    private CreditLineVo line;

    private List<ApproveLogVo> approvals = new ArrayList<>();

    private CreditRemoteSummaryVo riskSummary;

    private CreditRemoteSummaryVo mallSummary;

    private List<CreditAdminReviewVo> reviews = new ArrayList<>();
}

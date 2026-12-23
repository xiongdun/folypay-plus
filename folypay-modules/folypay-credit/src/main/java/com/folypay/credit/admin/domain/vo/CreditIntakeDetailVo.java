package com.folypay.credit.admin.domain.vo;

import com.folypay.credit.domain.vo.CreditApplyVo;
import com.folypay.credit.domain.vo.CreditCustomerConsentVo;
import com.folypay.credit.domain.vo.FlowNodeLogVo;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 进件运营详情：双状态、授权摘要、流程节点、报文摘要与恢复信息。
 */
@Data
public class CreditIntakeDetailVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private CreditApplyVo apply;

    private String applyVersion;

    private CreditPayloadSummaryVo payloadSummary;

    private List<CreditCustomerConsentVo> consents = new ArrayList<>();

    private List<FlowNodeLogVo> flowNodes = new ArrayList<>();

    private CreditIntakeRecoveryVo recovery;

    private boolean rawPayloadAvailable;
}

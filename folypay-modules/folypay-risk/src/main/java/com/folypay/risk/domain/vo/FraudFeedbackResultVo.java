package com.folypay.risk.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 欺诈确认回流结果，返回写入的名单、特征与样本标签。
 */
@Data
public class FraudFeedbackResultVo implements Serializable {

    private Long decisionId;
    private String confirmationSource;
    private String reasonCode;
    private List<RiskListEntryVo> listEntries = new ArrayList<>();
    private Integer featureFactCount = 0;
    private Integer relationEdgeCount = 0;
    private Long sampleId;
    private Long sampleLabelId;
    private String sampleLabelType;
    private String rejectFlag;
    private String rejectInferenceMethod;
    private boolean duplicate;
}

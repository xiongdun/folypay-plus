package com.folypay.risk.domain.vo;

import com.folypay.risk.domain.RiskPostloanSample;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/** 贷后处置样本查询对象。 */
@Data
@AutoMapper(target = RiskPostloanSample.class)
public class RiskPostloanSampleVo implements Serializable {
    private Long sampleId;
    private String sampleNo;
    private Long actionId;
    private Long customerId;
    private Long loanContractId;
    private LocalDateTime observationTime;
    private LocalDateTime performanceEndTime;
    private String channel;
    private String customerGroup;
}

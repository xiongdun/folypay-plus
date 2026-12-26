package com.folypay.risk.domain.bo;

import lombok.Data;

import java.io.Serializable;

/** 风险告警确认、定位、处理、恢复复核与复盘参数。 */
@Data
public class RiskAlertClosureBo implements Serializable {
    private String category;
    private String reason;
    private String locatedVersion;
    private String action;
    private Boolean recovered;
    private String result;
    private String conclusion;
    private String note;
}

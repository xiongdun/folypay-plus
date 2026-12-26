package com.folypay.risk.domain.bo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** 拒绝推断口径、方法、权重版本及报告样本范围业务对象。 */
@Data
public class RejectInferenceBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 推断方法(IPW/PARZEN/HECKMAN) */
    private String method;
    /** 权重版本 */
    private String weightVersion;
    /** 抽样概率(IPW必填) */
    private BigDecimal samplingRate;
    /** 拒绝样本推断坏率(0至1) */
    private BigDecimal inferredBadRate;
    /** 逆米尔斯比率(HECKMAN必填) */
    private BigDecimal inverseMillsLambda;
    /** 参与报告或冻结的样本ID */
    private List<Long> sampleIds = new ArrayList<>();
}

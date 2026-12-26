package com.folypay.risk.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 内部勾结风险预警详情，按查看权限返回脱敏或原始样本清单。
 */
@Data
public class RiskInsiderAlertDetailVo implements Serializable {

    private RiskInsiderAlertVo alert;
    private Map<String, Object> comparisonMetrics;
    private List<Map<String, Object>> samples;
    private boolean sensitiveMasked;
}

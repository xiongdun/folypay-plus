package com.folypay.credit.admin.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 获客授信/贷后借据审计时间线。无记录时 events 为空，不补造虚假节点。
 */
@Data
public class CreditAuditTimelineVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String businessType;

    private Long businessId;

    private String businessNo;

    private Long customerId;

    private String contractNo;

    private String billNo;

    private String mallOrderNo;

    private LocalDateTime generatedTime;

    private Map<String, Integer> sourceCounts = new LinkedHashMap<>();

    private List<CreditAuditEventVo> events = new ArrayList<>();
}

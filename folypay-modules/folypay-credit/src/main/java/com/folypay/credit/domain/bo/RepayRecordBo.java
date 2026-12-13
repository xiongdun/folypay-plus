package com.folypay.credit.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import com.folypay.credit.domain.RepayRecord;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 还款流水业务对象 repay_record
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@AutoMapper(target = RepayRecord.class, reverseConvertGenerate = false)
public class RepayRecordBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    private Long recordId;

    /**
     * 关联还款申请ID
     */
    private Long repayApplyId;

    /**
     * 关联用信合同ID
     */
    private Long loanContractId;

    /**
     * 关联授信合同ID
     */
    private Long creditContractId;

    /**
     * 关联还款计划ID
     */
    private Long scheduleId;

    /**
     * 客户ID
     */
    private Long customerId;

    /**
     * 还款总额
     */
    private BigDecimal amount;

    /**
     * 币种
     */
    private String currency;

    /**
     * 核销本金
     */
    private BigDecimal principalAmount;

    /**
     * 核销利息
     */
    private BigDecimal interestAmount;

    /**
     * 核销费用
     */
    private BigDecimal feeAmount;

    /**
     * 核销税费
     */
    private BigDecimal taxAmount;

    /**
     * 核销罚息
     */
    private BigDecimal overdueAmount;

    /**
     * 还款渠道
     */
    private String payChannel;

    /**
     * 通道流水号(SPEI/OXXO)
     */
    private String transNo;

    /**
     * 还款时间
     */
    private LocalDateTime repayTime;

    /**
     * 合作方请求流水号
     */
    private String partnerReqNo;

    /**
     * 流水状态
     */
    private String bizStatus;

    /**
     * 备注
     */
    private String remark;

    /**
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();

}

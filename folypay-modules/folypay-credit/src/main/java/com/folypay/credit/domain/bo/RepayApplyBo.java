package com.folypay.credit.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import com.folypay.credit.domain.RepayApply;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 还款申请业务对象 repay_apply
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@AutoMapper(target = RepayApply.class, reverseConvertGenerate = false)
public class RepayApplyBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    private Long repayApplyId;

    /**
     * 还款申请编号
     */
    private String applyNo;

    /**
     * 关联用信合同ID
     */
    private Long loanContractId;

    /**
     * 关联授信合同ID
     */
    private Long creditContractId;

    /**
     * 客户ID
     */
    private Long customerId;

    /**
     * 还款类型
     */
    private String repayType;

    /**
     * 还款金额
     */
    private BigDecimal repayAmount;

    /**
     * 币种
     */
    private String currency;

    /**
     * 还款渠道
     */
    private String payChannel;

    /**
     * 扣款CLABE
     */
    private String clabe;

    /**
     * OXXO参考号
     */
    private String oxxoReference;

    /** 支付通道扣款流水号 */
    private String paymentTransNo;

    /** 指定核销期次，可为空；非空时必须在借据还款计划范围内 */
    private Integer periodNo;

    /**
     * 申请时间
     */
    private LocalDateTime repayTime;

    /**
     * 核销时间
     */
    private LocalDateTime verifyTime;

    /**
     * 合作方请求流水号
     */
    private String partnerReqNo;

    /**
     * 扣款流程状态
     */
    private String processStatus;

    /**
     * 核销状态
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

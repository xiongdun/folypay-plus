package com.folypay.credit.domain.vo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import com.folypay.credit.domain.RepayApply;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 还款申请视图对象 repay_apply
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@AutoMapper(target = RepayApply.class)
public class RepayApplyVo implements Serializable {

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

    /** 指定收款期次，空表示按顺序冲销 */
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
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间，映射为管理端读取版本。
     */
    private LocalDateTime updateTime;

}

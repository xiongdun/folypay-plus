package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.folypay.common.mybatis.core.domain.BaseEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 还款申请 repay_apply
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("repay_apply")
public class RepayApply extends BaseEntity {

    /**
     * 主键
     */
    @TableId(value = "repay_apply_id")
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

    /** 指定核销期次；空表示按现有顺序冲销规则处理全部到期/提前结清金额 */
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
     * 删除标志(0存在 1删除)
     */
    @TableLogic
    private String delFlag;

}

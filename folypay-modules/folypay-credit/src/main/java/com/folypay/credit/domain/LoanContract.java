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
 * 用信合同 loan_contract
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("loan_contract")
public class LoanContract extends BaseEntity {

    /**
     * 主键
     */
    @TableId(value = "loan_contract_id")
    private Long loanContractId;

    /**
     * 借据编号(系统唯一)
     */
    private String billNo;

    /**
     * 借款合同上的标志编号
     */
    private String contractNo;

    /**
     * 关联授信合同ID
     */
    private Long creditContractId;

    /**
     * 关联用信申请ID
     */
    private Long loanApplyId;

    /**
     * 额度账户ID
     */
    private Long lineId;

    /**
     * 客户ID
     */
    private Long customerId;

    /**
     * 产品ID
     */
    private Long productId;

    /**
     * 放款本金
     */
    private BigDecimal principal;

    /**
     * 币种
     */
    private String currency;

    /**
     * 执行年利率
     */
    private BigDecimal interestRate;

    /**
     * CAT总年化成本
     */
    private BigDecimal catRate;

    /**
     * 还款方式
     */
    private String repayMethod;

    /**
     * 借款期数
     */
    private Integer loanTerm;

    /**
     * 总利息
     */
    private BigDecimal totalInterest;

    /**
     * 总税费(IVA)
     */
    private BigDecimal totalTax;

    /**
     * 本息费合计
     */
    private BigDecimal totalAmount;

    /**
     * 放款时间
     */
    private LocalDateTime disburseTime;

    /**
     * 放款CLABE账户
     */
    private String disburseClabe;

    /**
     * 放款渠道(SPEI)
     */
    private String disburseChannel;

    /**
     * 放款通道流水号
     */
    private String disburseTransNo;

    /**
     * 结清时间
     */
    private LocalDateTime settleTime;

    /**
     * 合作方请求流水号
     */
    private String partnerReqNo;

    /**
     * 放款流程状态
     */
    private String processStatus;

    /**
     * 合同状态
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

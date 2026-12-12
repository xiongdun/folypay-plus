package org.dromara.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.dromara.common.mybatis.core.domain.BaseEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 还款流水 repay_record
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("repay_record")
public class RepayRecord extends BaseEntity {

    /**
     * 主键
     */
    @TableId(value = "record_id")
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
     * 删除标志(0存在 1删除)
     */
    @TableLogic
    private String delFlag;

}

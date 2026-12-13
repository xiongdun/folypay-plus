package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.folypay.common.mybatis.core.domain.BaseEntity;

import java.math.BigDecimal;

/**
 * 额度变动流水 credit_line_log
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_line_log")
public class CreditLineLog extends BaseEntity {

    /**
     * 主键
     */
    @TableId(value = "log_id")
    private Long logId;

    /**
     * 额度账户ID
     */
    private Long lineId;

    /**
     * 变动类型
     */
    private String changeType;

    /**
     * 变动金额
     */
    private BigDecimal changeAmount;

    /**
     * 变动前总额度
     */
    private BigDecimal beforeTotal;

    /**
     * 变动后总额度
     */
    private BigDecimal afterTotal;

    /**
     * 变动前已用额度
     */
    private BigDecimal beforeUsed;

    /**
     * 变动后已用额度
     */
    private BigDecimal afterUsed;

    /**
     * 变动前可用额度
     */
    private BigDecimal beforeAvailable;

    /**
     * 变动后可用额度
     */
    private BigDecimal afterAvailable;

    /**
     * 变动前冻结额度
     */
    private BigDecimal beforeFrozen;

    /**
     * 变动后冻结额度
     */
    private BigDecimal afterFrozen;

    /**
     * 变更原因
     */
    private String changeReason;

    /**
     * 关联单据类型
     */
    private String refType;

    /**
     * 关联单据号
     */
    private String refNo;

    /**
     * 操作人
     */
    private String operator;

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

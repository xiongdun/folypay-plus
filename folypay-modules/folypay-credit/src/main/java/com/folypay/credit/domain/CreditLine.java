package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.folypay.common.mybatis.core.domain.BaseEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 额度账户 credit_line
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_line")
public class CreditLine extends BaseEntity {

    /**
     * 主键
     */
    @TableId(value = "line_id")
    private Long lineId;

    /**
     * 关联授信合同ID
     */
    private Long creditContractId;

    /**
     * 客户ID
     */
    private Long customerId;

    /**
     * 产品ID
     */
    private Long productId;

    /**
     * 授信总额度
     */
    private BigDecimal totalAmount;

    /**
     * 已用额度
     */
    private BigDecimal usedAmount;

    /**
     * 可用额度
     */
    private BigDecimal availableAmount;

    /**
     * 冻结额度
     */
    private BigDecimal frozenAmount;

    /**
     * 币种
     */
    private String currency;

    /**
     * 生效日期
     */
    private LocalDateTime effectiveDate;

    /**
     * 到期日期
     */
    private LocalDateTime expireDate;

    /**
     * 乐观锁
     */
    @Version
    private Integer version;

    /**
     * 额度状态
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

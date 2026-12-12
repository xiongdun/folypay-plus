package org.dromara.credit.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import org.dromara.credit.domain.RepaySchedule;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 还款计划业务对象 repay_schedule
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@AutoMapper(target = RepaySchedule.class, reverseConvertGenerate = false)
public class RepayScheduleBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    private Long scheduleId;

    /**
     * 关联用信合同ID
     */
    private Long loanContractId;

    /**
     * 关联授信合同ID
     */
    private Long creditContractId;

    /**
     * 期次
     */
    private Integer period;

    /**
     * 应还日期
     */
    private LocalDateTime dueDate;

    /**
     * 应还本金
     */
    private BigDecimal principal;

    /**
     * 应还利息
     */
    private BigDecimal interest;

    /**
     * 应还费用
     */
    private BigDecimal fee;

    /**
     * 应还税费(IVA)
     */
    private BigDecimal tax;

    /**
     * 罚息/滞纳金
     */
    private BigDecimal overdueFee;

    /**
     * 已还本金
     */
    private BigDecimal paidPrincipal;

    /**
     * 已还利息
     */
    private BigDecimal paidInterest;

    /**
     * 已还费用
     */
    private BigDecimal paidFee;

    /**
     * 已还税费
     */
    private BigDecimal paidTax;

    /**
     * 剩余应还
     */
    private BigDecimal remainAmount;

    /**
     * 本期OXXO付款参考号
     */
    private String oxxoReference;

    /**
     * 实际结清日
     */
    private LocalDateTime settleDate;

    /**
     * 计划状态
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

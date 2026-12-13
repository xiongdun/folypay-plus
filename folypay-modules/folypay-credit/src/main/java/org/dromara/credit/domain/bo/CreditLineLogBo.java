package org.dromara.credit.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import org.dromara.credit.domain.CreditLineLog;

import java.math.BigDecimal;
import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 额度变动流水业务对象 credit_line_log
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@AutoMapper(target = CreditLineLog.class, reverseConvertGenerate = false)
public class CreditLineLogBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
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
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();

}

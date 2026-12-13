package com.folypay.credit.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import com.folypay.credit.domain.CreditLine;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 额度账户业务对象 credit_line
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@AutoMapper(target = CreditLine.class, reverseConvertGenerate = false)
public class CreditLineBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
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
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();

}

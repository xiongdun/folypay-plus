package org.dromara.credit.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import org.dromara.credit.domain.CreditContract;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 授信合同业务对象 credit_contract
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@AutoMapper(target = CreditContract.class, reverseConvertGenerate = false)
public class CreditContractBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    private Long contractId;

    /**
     * 授信合同编号
     */
    private String contractNo;

    /**
     * 关联授信申请ID
     */
    private Long applyId;

    /**
     * 客户ID
     */
    private Long customerId;

    /**
     * 产品ID
     */
    private Long productId;

    /**
     * 合同额度
     */
    private BigDecimal contractAmount;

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
     * 签订日期
     */
    private LocalDateTime signDate;

    /**
     * 生效日期
     */
    private LocalDateTime effectiveDate;

    /**
     * 到期日期
     */
    private LocalDateTime expireDate;

    /**
     * 合同文件(OSS)
     */
    private String fileUrl;

    /**
     * 合作方请求流水号
     */
    private String partnerReqNo;

    /**
     * 签约流程状态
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
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();

}

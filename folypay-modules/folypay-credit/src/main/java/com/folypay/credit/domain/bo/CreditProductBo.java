package com.folypay.credit.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import com.folypay.credit.domain.CreditProduct;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 信贷产品业务对象 credit_product
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@AutoMapper(target = CreditProduct.class, reverseConvertGenerate = false)
public class CreditProductBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 产品ID
     */
    private Long productId;

    /**
     * 产品编码
     */
    @NotBlank(message = "产品编码不能为空")
    private String productCode;

    /**
     * 产品名称
     */
    @NotBlank(message = "产品名称不能为空")
    private String productName;

    /**
     * 西班牙语产品名
     */
    private String productNameEs;

    /**
     * 产品类型
     */
    @NotBlank(message = "产品类型不能为空")
    private String productType;

    /**
     * 币种
     */
    private String currency;

    /**
     * 额度模式
     */
    private String creditMode;

    /**
     * 最小授信额度
     */
    private BigDecimal minAmount;

    /**
     * 最大授信额度
     */
    private BigDecimal maxAmount;

    /**
     * 最小期限(期数)
     */
    private Integer minTerm;

    /**
     * 最大期限(期数)
     */
    private Integer maxTerm;

    /**
     * 期限单位
     */
    private String termUnit;

    /**
     * 年利率(小数)
     */
    @NotNull(message = "年利率不能为空")
    private BigDecimal interestRate;

    /**
     * CAT总年化成本
     */
    private BigDecimal catRate;

    /**
     * 逾期罚息年利率
     */
    private BigDecimal overdueRate;

    /**
     * 滞纳金(固定)
     */
    private BigDecimal lateFee;

    /**
     * 税率(IVA)
     */
    private BigDecimal taxRate;

    /**
     * 服务/手续费率
     */
    private BigDecimal feeRate;

    /**
     * 还款方式
     */
    private String repayMethod;

    /**
     * 支持还款渠道
     */
    private String supportChannels;

    /**
     * 宽限期(天)
     */
    private Integer graceDays;

    /**
     * 产品生效日
     */
    private LocalDateTime effectiveDate;

    /**
     * 产品失效日
     */
    private LocalDateTime expireDate;

    /**
     * 产品状态
     */
    private String bizStatus;

    /** 最终风险通过后是否允许自动授信生效(Y/N) */
    private String riskAutoGrant;

    /**
     * 备注
     */
    private String remark;

    /**
     * 编辑/生命周期命令读取的产品版本（updateTime）；旧调用可空。
     */
    private String expectedVersion;

    /**
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();

}

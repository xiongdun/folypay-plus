package com.folypay.credit.domain.vo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import org.apache.fesod.sheet.annotation.ExcelIgnoreUnannotated;
import org.apache.fesod.sheet.annotation.ExcelProperty;
import com.folypay.credit.domain.CreditProduct;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 信贷产品视图对象 credit_product
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@ExcelIgnoreUnannotated
@AutoMapper(target = CreditProduct.class)
public class CreditProductVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 产品ID
     */
    @ExcelProperty(value = "产品ID")
    private Long productId;

    /**
     * 产品编码
     */
    @ExcelProperty(value = "产品编码")
    private String productCode;

    /**
     * 产品名称
     */
    @ExcelProperty(value = "产品名称")
    private String productName;

    /**
     * 西班牙语产品名
     */
    @ExcelProperty(value = "西班牙语产品名")
    private String productNameEs;

    /**
     * 产品类型
     */
    @ExcelProperty(value = "产品类型")
    private String productType;

    /**
     * 币种
     */
    @ExcelProperty(value = "币种")
    private String currency;

    /**
     * 额度模式
     */
    @ExcelProperty(value = "额度模式")
    private String creditMode;

    /**
     * 最小授信额度
     */
    @ExcelProperty(value = "最小授信额度")
    private BigDecimal minAmount;

    /**
     * 最大授信额度
     */
    @ExcelProperty(value = "最大授信额度")
    private BigDecimal maxAmount;

    /**
     * 最小期限(期数)
     */
    @ExcelProperty(value = "最小期限(期数)")
    private Integer minTerm;

    /**
     * 最大期限(期数)
     */
    @ExcelProperty(value = "最大期限(期数)")
    private Integer maxTerm;

    /**
     * 期限单位
     */
    @ExcelProperty(value = "期限单位")
    private String termUnit;

    /**
     * 年利率(小数)
     */
    @ExcelProperty(value = "年利率(小数)")
    private BigDecimal interestRate;

    /**
     * CAT总年化成本
     */
    @ExcelProperty(value = "CAT总年化成本")
    private BigDecimal catRate;

    /**
     * 逾期罚息年利率
     */
    @ExcelProperty(value = "逾期罚息年利率")
    private BigDecimal overdueRate;

    /**
     * 滞纳金(固定)
     */
    @ExcelProperty(value = "滞纳金(固定)")
    private BigDecimal lateFee;

    /**
     * 税率(IVA)
     */
    @ExcelProperty(value = "税率(IVA)")
    private BigDecimal taxRate;

    /**
     * 服务/手续费率
     */
    @ExcelProperty(value = "服务/手续费率")
    private BigDecimal feeRate;

    /**
     * 还款方式
     */
    @ExcelProperty(value = "还款方式")
    private String repayMethod;

    /**
     * 支持还款渠道
     */
    @ExcelProperty(value = "支持还款渠道")
    private String supportChannels;

    /**
     * 宽限期(天)
     */
    @ExcelProperty(value = "宽限期(天)")
    private Integer graceDays;

    /**
     * 产品生效日
     */
    @ExcelProperty(value = "产品生效日")
    private LocalDateTime effectiveDate;

    /**
     * 产品失效日
     */
    @ExcelProperty(value = "产品失效日")
    private LocalDateTime expireDate;

    /**
     * 产品状态
     */
    @ExcelProperty(value = "产品状态")
    private String bizStatus;

    /** 最终风险通过后是否允许自动授信生效(Y/N) */
    private String riskAutoGrant;

    /** 当前生效风险配置版本ID */
    private Long currentRiskConfigId;

    /**
     * 备注
     */
    @ExcelProperty(value = "备注")
    private String remark;

    /**
     * 客户端读取版本（更新时间），用于编辑和生命周期命令的乐观校验。
     */
    private String rowVersion;

    /**
     * 更新时间，用于映射 rowVersion。
     */
    private LocalDateTime updateTime;

    /**
     * 创建时间
     */
    @ExcelProperty(value = "创建时间")
    private LocalDateTime createTime;

}

package com.folypay.credit.api.domain.apply;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 进件工作/职业信息
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
public class EmploymentInfo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 就业类型(formal正式 informal非正式 independiente自雇 jubilado退休)
     */
    private String employmentType;

    /**
     * 雇主名称
     */
    private String employerName;

    /**
     * 雇主RFC税号
     */
    private String employerRfc;

    /**
     * 职业
     */
    private String occupation;

    /**
     * 行业
     */
    private String industry;

    /**
     * 月收入
     */
    private BigDecimal monthlyIncome;

    /**
     * 收入证明类型(nomina工资单 efectivo现金 otros其他)
     */
    private String incomeProofType;

    /**
     * 工龄(月)
     */
    private Integer seniorityMonths;

    /**
     * 发薪频率(semanal周 quincenal双周 mensual月)
     */
    private String payFrequency;

    /**
     * 公司地址
     */
    private String companyAddress;

    /**
     * 公司电话
     */
    private String companyPhone;

}

package com.folypay.credit.domain.vo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import org.apache.fesod.sheet.annotation.ExcelIgnoreUnannotated;
import org.apache.fesod.sheet.annotation.ExcelProperty;
import com.folypay.credit.domain.CreditCustomer;
import com.folypay.common.sensitive.annotation.Sensitive;
import com.folypay.common.sensitive.core.SensitiveStrategy;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 信贷客户视图对象 credit_customer
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@ExcelIgnoreUnannotated
@AutoMapper(target = CreditCustomer.class)
public class CreditCustomerVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 业务档案头主键
     */
    private Long id;

    /**
     * 授信申请ID
     */
    private Long applyId;

    /**
     * 自然人客户ID
     */
    private Long customerId;

    /**
     * 客户编号
     */
    private String customerNo;

    /**
     * 关联平台用户ID
     */
    private Long userId;

    /**
     * 姓名
     */
    @Sensitive(strategy = SensitiveStrategy.CHINESE_NAME, perms = "credit:customer:sensitive")
    private String customerName;

    /**
     * CURP人口登记唯一码
     */
    @Sensitive(strategy = SensitiveStrategy.ID_CARD, perms = "credit:customer:sensitive")
    private String curp;

    /**
     * RFC税号
     */
    @Sensitive(strategy = SensitiveStrategy.ID_CARD, perms = "credit:customer:sensitive")
    private String rfc;

    /**
     * INE选举身份证号
     */
    @Sensitive(strategy = SensitiveStrategy.ID_CARD, perms = "credit:customer:sensitive")
    private String ine;

    /**
     * 性别
     */
    private String gender;

    /**
     * 出生日期
     */
    private LocalDateTime birthday;

    /**
     * 手机号(含+52)
     */
    @Sensitive(strategy = SensitiveStrategy.PHONE, perms = "credit:customer:sensitive")
    private String mobile;

    /**
     * 邮箱
     */
    @Sensitive(strategy = SensitiveStrategy.EMAIL, perms = "credit:customer:sensitive")
    private String email;

    /**
     * 州
     */
    private String state;

    /**
     * 市
     */
    private String municipality;

    /**
     * 社区
     */
    private String colonia;

    /**
     * 邮编CP
     */
    private String postalCode;

    /**
     * 街道门牌
     */
    @Sensitive(strategy = SensitiveStrategy.ADDRESS, perms = "credit:customer:sensitive")
    private String street;

    /**
     * CLABE银行标准账号
     */
    @Sensitive(strategy = SensitiveStrategy.BANK_CARD, perms = "credit:customer:sensitive")
    private String clabe;

    /**
     * 银行代码
     */
    private String bankCode;

    /**
     * 银行名称
     */
    private String bankName;

    /**
     * 职业
     */
    private String occupation;

    /**
     * 月收入
     */
    private BigDecimal monthlyIncome;

    /**
     * 征信评分
     */
    private Integer buroScore;

    /**
     * KYC等级
     */
    private String kycLevel;

    /**
     * INE证件正面照
     */
    private String ineFrontUrl;

    /**
     * INE证件背面照
     */
    private String ineBackUrl;

    /**
     * 活体自拍照
     */
    private String selfieUrl;

    /**
     * 设备指纹
     */
    private String deviceId;

    /**
     * 注册IP
     */
    private String registerIp;

    /**
     * 进件渠道
     */
    private String registerChannel;

    /**
     * 语言偏好
     */
    private String lang;

    /**
     * KYC流程状态
     */
    private String processStatus;

    /**
     * 客户状态
     */
    private String bizStatus;

    /**
     * 合作方请求流水号
     */
    private String partnerReqNo;

    /**
     * 备注
     */
    private String remark;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

}

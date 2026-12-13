package com.folypay.credit.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import com.folypay.credit.domain.CreditCustomer;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 信贷客户业务对象 credit_customer
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@AutoMapper(target = CreditCustomer.class, reverseConvertGenerate = false)
public class CreditCustomerBo implements Serializable {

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
    @NotBlank(message = "姓名不能为空")
    private String customerName;

    /**
     * CURP人口登记唯一码
     */
    @NotBlank(message = "CURP不能为空")
    private String curp;

    /**
     * RFC税号
     */
    private String rfc;

    /**
     * INE选举身份证号
     */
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
    @NotBlank(message = "手机号不能为空")
    private String mobile;

    /**
     * 邮箱
     */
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
    private String street;

    /**
     * CLABE银行标准账号
     */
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
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();

}

package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import com.folypay.common.encrypt.annotation.EncryptField;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 信贷客户信息表 credit_customer
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_customer")
public class CreditCustomer extends BaseEntity {

    /**
     * 业务档案头主键
     */
    @TableId(value = "id")
    private Long id;

    /**
     * 授信申请ID
     */
    private Long applyId;

    /**
     * 自然人客户ID(关联customer_info)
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
    private String customerName;

    /**
     * CURP人口登记唯一码
     */
    @EncryptField
    @TableField(insertStrategy = FieldStrategy.ALWAYS)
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
    @EncryptField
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
    @EncryptField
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
     * 当前申请全部必需身份验证通过的完成时间
     */
    private LocalDateTime kycCompletedTime;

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
     * 删除标志(0存在 1删除)
     */
    @TableLogic
    private String delFlag;

}

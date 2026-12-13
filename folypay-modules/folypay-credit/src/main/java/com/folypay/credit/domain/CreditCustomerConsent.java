package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 进件授权记录 credit_customer_consent(业务级, 1:N)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_customer_consent")
public class CreditCustomerConsent extends BaseEntity {

    @TableId(value = "id")
    private Long id;

    private Long applyId;

    private Long customerId;

    private String documentType;

    @EncryptField
    private String documentNumber;

    private String customerName;

    /** 授权类型 */
    private String consentType;

    /** 告知版本 */
    private String noticeVersion;

    /** 授权方式(TACIT默示 EXPRESS明示 EXPRESS_WRITTEN明示书面) */
    private String consentMethod;

    /** 授权证据(签名/验证码编号等) */
    private String evidence;

    private LocalDateTime consentTime;

    private LocalDateTime revokedTime;

    private String ip;

    private String deviceId;

    private String remark;

    @TableLogic
    private String delFlag;

}

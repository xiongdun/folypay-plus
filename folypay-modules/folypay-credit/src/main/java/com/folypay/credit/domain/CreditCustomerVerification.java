package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 进件验证结果 credit_customer_verification(业务级, 1:N)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_customer_verification")
public class CreditCustomerVerification extends BaseEntity {

    @TableId(value = "id")
    private Long id;

    private Long applyId;

    private Long customerId;

    private String documentType;

    @EncryptField
    private String documentNumber;

    private String customerName;

    /** 验证类型 */
    private String checkType;

    /** 结果(PASS FAIL REVIEW) */
    private String result;

    private BigDecimal score;

    private String source;

    /** 原始响应 */
    private String rawResponse;

    private LocalDateTime checkedTime;

    private String remark;

    @TableLogic
    private String delFlag;

}

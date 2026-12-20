package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 既有申请正式资料提交快照，与首次创建进件报文分离。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_installment_intake")
public class CreditInstallmentIntake extends BaseEntity {
    @TableId(value = "intake_id")
    private Long intakeId;
    private String requestId;
    private Long applyId;
    private String mallOrderNo;
    private Long customerId;
    private String requestHash;
    @EncryptField
    private String payloadJson;
    private LocalDateTime receiveTime;
    @Version
    private Integer version;
}

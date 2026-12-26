package com.folypay.credit.domain.vo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 身份验证请求内部查询视图，字段由MapStruct按实体映射。 */
@Data
@AutoMapper(target = com.folypay.credit.domain.CreditIdentityVerification.class)
public class CreditIdentityVerificationVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private Long verificationId;
    private String verificationRequestId;
    private Long applyId;
    private String creditApplyNo;
    private String mallOrderNo;
    private Long customerId;
    private String verificationType;
    private Long decisionId;
    private Long stepUpId;
    private Integer attemptLimit;
    private Integer attemptNo;
    private String status;
}

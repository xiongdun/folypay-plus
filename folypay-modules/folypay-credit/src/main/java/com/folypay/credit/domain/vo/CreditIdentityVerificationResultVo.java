package com.folypay.credit.domain.vo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 身份验证历史结果内部查询视图。 */
@Data
@AutoMapper(target = com.folypay.credit.domain.CreditIdentityVerificationResult.class)
public class CreditIdentityVerificationResultVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private Long resultId;
    private String verificationRequestId;
    private Long applyId;
    private String observationType;
    private String status;
}

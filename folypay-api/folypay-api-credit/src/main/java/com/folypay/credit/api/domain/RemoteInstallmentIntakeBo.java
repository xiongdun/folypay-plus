package com.folypay.credit.api.domain;

import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 按既有分期申请补全正式资料的幂等命令，不执行新建进件。 */
@Data
public class RemoteInstallmentIntakeBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private String requestId;
    private String mallOrderNo;
    private String creditApplyNo;
    private Long customerId;
    private RemoteApplyMessage payload;
}

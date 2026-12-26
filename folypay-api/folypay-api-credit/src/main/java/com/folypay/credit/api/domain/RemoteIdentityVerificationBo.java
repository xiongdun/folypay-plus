package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 按申请发起身份验证的幂等命令。 */
@Data
public class RemoteIdentityVerificationBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 调用方生成的稳定验证请求号，重试和恢复保持不变。 */
    private String verificationRequestId;
    private String mallOrderNo;
    private String creditApplyNo;
    private Long customerId;
    /** 风险触发加验时的来源决策ID；普通首次KYC为空。 */
    private Long decisionId;
    /** 风险触发加验指令ID；普通首次KYC为空。 */
    private Long stepUpId;
    /** OCR/LIVENESS/FACE_MATCH。 */
    private String verificationType;
    /** common-oss/resource受控对象引用，只接受oss://对象键，不接受URL或正文。 */
    private String evidenceResourceRef;
    /** 影像明文或约定规范化内容的SHA-256，64位十六进制。 */
    private String evidenceSha256;
    /** 当前证件版本指纹；证件变化时必须使用新验证请求号。 */
    private String documentHash;
}

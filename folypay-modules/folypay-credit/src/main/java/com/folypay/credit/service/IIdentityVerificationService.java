package com.folypay.credit.service;

import com.folypay.credit.api.domain.RemoteIdentityVerificationBo;
import com.folypay.credit.api.domain.RemoteIdentityVerificationVo;

import java.util.List;

/** 申请级身份验证、人工核对、证据访问及原号恢复服务。 */
public interface IIdentityVerificationService {

    RemoteIdentityVerificationVo start(RemoteIdentityVerificationBo request);

    RemoteIdentityVerificationVo query(String mallOrderNo, String creditApplyNo, Long customerId,
                                       String verificationRequestId);

    RemoteIdentityVerificationVo recover(String mallOrderNo, String creditApplyNo, Long customerId,
                                         String verificationRequestId);

    /** OCR人工核对；仅PENDING_REVIEW可核对，历史结果追加保存。 */
    RemoteIdentityVerificationVo reviewOcr(String mallOrderNo, String creditApplyNo, Long customerId,
                                           String verificationRequestId, boolean approved,
                                           String reviewer, String reason);

    /** 边界结果人工复核；支持活体/人脸等PENDING_REVIEW验证，历史结果追加保存。 */
    RemoteIdentityVerificationVo reviewManual(String mallOrderNo, String creditApplyNo, Long customerId,
                                              String verificationRequestId, boolean approved,
                                              String reviewer, String reason);

    /** 查询申请全部验证尝试，不按最后一次成功覆盖历史。 */
    List<RemoteIdentityVerificationVo> listHistory(String mallOrderNo, String creditApplyNo, Long customerId);

    /** 敏感权限和归属均通过后才生成短期URL；无权限时抛出业务异常。 */
    String createEvidenceTemporaryUrl(String mallOrderNo, String creditApplyNo, Long customerId,
                                      String verificationRequestId, boolean sensitivePermissionGranted);

    /** 计算申请当前KYC状态，不读取其他订单的完成标记。 */
    String currentKycStatus(Long applyId);
}

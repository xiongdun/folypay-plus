package com.folypay.credit.core.impl;

import cn.hutool.crypto.digest.DigestUtil;
import com.folypay.credit.api.domain.RemoteIdentityOcrFieldVo;
import com.folypay.credit.api.domain.RemoteIdentityVerificationBo;
import com.folypay.credit.core.identity.IdentityProviderResult;
import com.folypay.credit.core.identity.IdentityVerificationProvider;
import com.folypay.credit.domain.CreditIdentityVerification;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/** 非生产成功Mock；仅由sys_config开关选择，生产Profile永不加载。 */
@Component
@Profile("!prod & !production")
public class MockIdentityVerificationProvider implements IdentityVerificationProvider {

    @Override
    public String providerCode() {
        return "MOCK";
    }

    @Override
    public String providerVersion() {
        return "mock-v1";
    }

    @Override
    public IdentityProviderResult start(RemoteIdentityVerificationBo request) {
        return result(request.getVerificationRequestId(), request.getVerificationType(), request.getCustomerId(),
            request.getMallOrderNo());
    }

    @Override
    public IdentityProviderResult query(CreditIdentityVerification verification) {
        return result(verification.getVerificationRequestId(), verification.getVerificationType(),
            verification.getCustomerId(), verification.getMallOrderNo());
    }

    private IdentityProviderResult result(String requestId, String type, Long customerId, String mallOrderNo) {
        IdentityProviderResult result = new IdentityProviderResult();
        result.setProviderRequestId("MOCK-" + requestId);
        result.setStatus("PASS");
        result.setScore(BigDecimal.ONE);
        result.setProviderDecided(true);
        if ("OCR".equals(type)) {
            RemoteIdentityOcrFieldVo documentType = new RemoteIdentityOcrFieldVo();
            documentType.setFieldName("documentType");
            documentType.setFieldValue("INE");
            documentType.setConfidence(BigDecimal.ONE);
            RemoteIdentityOcrFieldVo documentNumber = new RemoteIdentityOcrFieldVo();
            documentNumber.setFieldName("documentNumber");
            documentNumber.setFieldValue("MOCK_DOCUMENT");
            documentNumber.setConfidence(BigDecimal.ONE);
            result.setOcrFields(List.of(documentType, documentNumber));
        }
        if ("LIVENESS".equals(type)) {
            result.setCaptureResourceRef("oss://credit/identity/mock/" + customerId + "/liveness-capture");
            result.setCaptureSha256(DigestUtil.sha256Hex(String.join("|", "MOCK_LIVENESS_CAPTURE",
                requestId, mallOrderNo, String.valueOf(customerId))));
        }
        return result;
    }
}

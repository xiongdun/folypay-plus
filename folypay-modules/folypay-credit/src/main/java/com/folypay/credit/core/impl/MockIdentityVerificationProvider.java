package com.folypay.credit.core.impl;

import com.folypay.credit.api.domain.RemoteIdentityOcrFieldVo;
import com.folypay.credit.api.domain.RemoteIdentityVerificationBo;
import com.folypay.credit.config.properties.CreditIdentityProperties;
import com.folypay.credit.core.identity.IdentityProviderResult;
import com.folypay.credit.core.identity.IdentityVerificationProvider;
import com.folypay.credit.domain.CreditIdentityVerification;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.List;

/** 非生产显式Mock；默认只返回处理中，生产Profile永不加载。 */
@Component
@Profile("!prod & !production")
@ConditionalOnProperty(prefix = "credit.identity", name = "provider", havingValue = "mock")
@RequiredArgsConstructor
public class MockIdentityVerificationProvider implements IdentityVerificationProvider {

    private final CreditIdentityProperties properties;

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
        return result(request.getVerificationRequestId(), request.getVerificationType());
    }

    @Override
    public IdentityProviderResult query(CreditIdentityVerification verification) {
        return result(verification.getVerificationRequestId(), verification.getVerificationType());
    }

    private IdentityProviderResult result(String requestId, String type) {
        IdentityProviderResult result = new IdentityProviderResult();
        result.setProviderRequestId("MOCK-" + requestId);
        result.setStatus(properties.getMock().getResult());
        result.setScore(properties.getMock().getScore());
        if ("OCR".equals(type) && "PASS".equalsIgnoreCase(properties.getMock().getResult())) {
            RemoteIdentityOcrFieldVo documentType = new RemoteIdentityOcrFieldVo();
            documentType.setFieldName("documentType");
            documentType.setFieldValue("INE");
            documentType.setConfidence(properties.getMock().getScore());
            RemoteIdentityOcrFieldVo documentNumber = new RemoteIdentityOcrFieldVo();
            documentNumber.setFieldName("documentNumber");
            documentNumber.setFieldValue("MOCK_DOCUMENT");
            documentNumber.setConfidence(properties.getMock().getScore());
            result.setOcrFields(List.of(documentType, documentNumber));
        }
        return result;
    }
}

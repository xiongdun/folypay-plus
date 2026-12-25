package com.folypay.credit.core.impl;

import com.folypay.credit.api.domain.RemoteIdentityVerificationBo;
import com.folypay.credit.core.identity.IdentityProviderResult;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 身份验证成功Mock返回值合同。 */
class MockIdentityVerificationProviderTest {

    private final MockIdentityVerificationProvider provider = new MockIdentityVerificationProvider();

    @Test
    void allThreeVerificationTypesReturnFinalSuccessValues() {
        IdentityProviderResult ocr = provider.start(request("OCR"));
        IdentityProviderResult liveness = provider.start(request("LIVENESS"));
        IdentityProviderResult faceMatch = provider.start(request("FACE_MATCH"));

        for (IdentityProviderResult result : java.util.List.of(ocr, liveness, faceMatch)) {
            assertEquals("PASS", result.getStatus());
            assertEquals(BigDecimal.ONE, result.getScore());
            assertTrue(result.isProviderDecided());
            assertTrue(result.getProviderRequestId().startsWith("MOCK-"));
        }
        assertFalse(ocr.getOcrFields().isEmpty());
        assertEquals(BigDecimal.ONE, ocr.getOcrFields().getFirst().getConfidence());
        assertTrue(liveness.getCaptureResourceRef().matches("^oss://credit/identity/mock/[0-9]+/liveness-capture$"));
        assertTrue(liveness.getCaptureSha256().matches("^[0-9a-f]{64}$"));
    }

    private RemoteIdentityVerificationBo request(String type) {
        RemoteIdentityVerificationBo request = new RemoteIdentityVerificationBo();
        request.setVerificationRequestId("REQ-MOCK-" + type);
        request.setVerificationType(type);
        request.setCustomerId(100L);
        request.setMallOrderNo("MO1");
        return request;
    }
}

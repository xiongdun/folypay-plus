package com.folypay.credit.service.impl;

import com.folypay.credit.api.domain.RemoteOrderEvidenceAssetVo;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditApplyVersion;
import com.folypay.credit.domain.CreditIdentityVerification;
import com.folypay.credit.domain.CreditInstallmentCommand;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditApplyVersionMapper;
import com.folypay.credit.mapper.CreditIdentityVerificationMapper;
import com.folypay.credit.mapper.CreditInstallmentCommandMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CreditOrderEvidenceServiceTest {
    private static final String ORDER_NO = "MSED7F7583FA10E22673AC0C8F";
    private static final String IDENTITY_REF = "oss://credit/identity/2138082498131341314/" + ORDER_NO + "/front.enc";
    private static final String BACK_REF = "oss://credit/identity/2138082498131341314/" + ORDER_NO + "/back.enc";
    private static final String SIGN_REF = "oss://credit/contract/2136713434365530114/" + ORDER_NO + "/sign.enc";

    private CreditApplyMapper applyMapper;
    private CreditApplyVersionMapper versionMapper;
    private CreditIdentityVerificationMapper verificationMapper;
    private CreditInstallmentCommandMapper commandMapper;
    private CreditOrderEvidenceService service;

    @BeforeEach
    void setUp() {
        applyMapper = mock(CreditApplyMapper.class);
        versionMapper = mock(CreditApplyVersionMapper.class);
        verificationMapper = mock(CreditIdentityVerificationMapper.class);
        commandMapper = mock(CreditInstallmentCommandMapper.class);
        service = new CreditOrderEvidenceService(applyMapper, versionMapper, verificationMapper, commandMapper,
            new JsonMapper());
    }

    @Test
    void returnsAvailableDocumentsLivenessFaceAndSignatureFromRealReferences() {
        CreditApply apply = new CreditApply();
        apply.setApplyId(100L);
        when(applyMapper.selectOne(any())).thenReturn(apply);
        CreditApplyVersion version = new CreditApplyVersion();
        version.setPayloadData("{\"documents\":[{\"docType\":\"INE_FRONT\",\"fileUrl\":\"" + IDENTITY_REF
            + "\"},{\"docType\":\"INE_BACK\",\"fileUrl\":\"" + BACK_REF + "\"}]}");
        when(versionMapper.selectLatestByApplyId(100L)).thenReturn(version);
        CreditIdentityVerification liveness = new CreditIdentityVerification();
        liveness.setCaptureResourceRef(IDENTITY_REF);
        liveness.setCompletedTime(LocalDateTime.of(2026, 12, 30, 1, 22));
        when(verificationMapper.selectOne(any())).thenReturn(liveness);
        CreditInstallmentCommand sign = new CreditInstallmentCommand();
        sign.setEvidenceResourceRef(SIGN_REF);
        sign.setCreateTime(LocalDateTime.of(2026, 12, 30, 1, 26));
        when(commandMapper.selectOne(any())).thenReturn(sign);

        Map<String, RemoteOrderEvidenceAssetVo> assets = byCode(service.getOrderEvidenceAssets(ORDER_NO));
        assertEquals(5, assets.size());
        assertEquals("IDENTITY_DOCUMENT", assets.get("INE_FRONT").getCategory());
        assertEquals("AVAILABLE", assets.get("INE_FRONT").getState());
        assertEquals(IDENTITY_REF, assets.get("INE_FRONT").getResourceRef());
        assertEquals(BACK_REF, assets.get("INE_BACK").getResourceRef());
        assertEquals("LIVENESS", assets.get("LIVENESS").getCategory());
        assertEquals("AVAILABLE", assets.get("LIVENESS").getState());
        assertEquals(IDENTITY_REF, assets.get("FACE_MATCH").getResourceRef());
        assertEquals("AVAILABLE", assets.get("FACE_MATCH").getState());
        assertEquals("SIGNATURE", assets.get("SIGNATURE").getCategory());
        assertEquals("AVAILABLE", assets.get("SIGNATURE").getState());
        assertEquals(SIGN_REF, assets.get("SIGNATURE").getResourceRef());
    }

    @Test
    void mockLivenessPlaceholderAndMissingItemsMarkedUnavailable() {
        CreditApply apply = new CreditApply();
        apply.setApplyId(100L);
        when(applyMapper.selectOne(any())).thenReturn(apply);
        CreditApplyVersion version = new CreditApplyVersion();
        version.setPayloadData("{\"documents\":[{\"docType\":\"INE_FRONT\",\"fileUrl\":\"" + IDENTITY_REF + "\"}]}");
        when(versionMapper.selectLatestByApplyId(100L)).thenReturn(version);
        CreditIdentityVerification liveness = new CreditIdentityVerification();
        liveness.setCaptureResourceRef("oss://credit/identity/mock/2136713434365530114/liveness-capture");
        when(verificationMapper.selectOne(any())).thenReturn(liveness);
        when(commandMapper.selectOne(any())).thenReturn(null);

        Map<String, RemoteOrderEvidenceAssetVo> assets = byCode(service.getOrderEvidenceAssets(ORDER_NO));
        assertEquals("AVAILABLE", assets.get("INE_FRONT").getState());
        assertEquals("UNAVAILABLE", assets.get("INE_BACK").getState());
        assertEquals("MISSING", assets.get("INE_BACK").getUnavailableReason());
        assertNull(assets.get("INE_BACK").getResourceRef());
        assertEquals("UNAVAILABLE", assets.get("LIVENESS").getState());
        assertEquals("MOCK_PLACEHOLDER", assets.get("LIVENESS").getUnavailableReason());
        assertNull(assets.get("LIVENESS").getResourceRef());
        assertEquals("UNAVAILABLE", assets.get("FACE_MATCH").getState());
        assertEquals("MOCK_PLACEHOLDER", assets.get("FACE_MATCH").getUnavailableReason());
        assertEquals("UNAVAILABLE", assets.get("SIGNATURE").getState());
        assertEquals("MISSING", assets.get("SIGNATURE").getUnavailableReason());
    }

    @Test
    void missingApplyStillReturnsCompleteUnavailableCatalog() {
        when(applyMapper.selectOne(any())).thenReturn(null);
        when(commandMapper.selectOne(any())).thenReturn(null);
        List<RemoteOrderEvidenceAssetVo> assets = service.getOrderEvidenceAssets(ORDER_NO);
        assertEquals(5, assets.size());
        assertTrue(assets.stream().allMatch(item -> "UNAVAILABLE".equals(item.getState())));
        assertTrue(assets.stream().allMatch(item -> "MISSING".equals(item.getUnavailableReason())));
        assertTrue(service.getOrderEvidenceAssets(" ").isEmpty());
    }

    private static Map<String, RemoteOrderEvidenceAssetVo> byCode(List<RemoteOrderEvidenceAssetVo> assets) {
        return assets.stream().collect(Collectors.toMap(RemoteOrderEvidenceAssetVo::getCode, Function.identity()));
    }
}

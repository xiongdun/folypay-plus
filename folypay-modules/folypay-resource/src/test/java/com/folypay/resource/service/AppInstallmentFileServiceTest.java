package com.folypay.resource.service;

import cn.hutool.crypto.digest.DigestUtil;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.api.RemoteCreditService;
import com.folypay.credit.api.domain.RemoteCreditJourneyVo;
import com.folypay.credit.api.domain.RemoteInstallmentSupplementVo;
import com.folypay.mall.api.RemoteMallService;
import com.folypay.mall.api.domain.RemoteInstallmentFileOwnershipVo;
import com.folypay.resource.api.domain.RemoteInstallmentFile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/** 客户影像归属、格式、加密和无永久URL回归。 */
class AppInstallmentFileServiceTest {

    private RemoteCreditService remoteCreditService;
    private RemoteMallService remoteMallService;
    private RemoteCreditJourneyVo journey;
    private CapturingFileService service;

    @BeforeEach
    void setUp() {
        remoteCreditService = Mockito.mock(RemoteCreditService.class);
        remoteMallService = Mockito.mock(RemoteMallService.class);
        service = new CapturingFileService();
        ReflectionTestUtils.setField(service, "remoteCreditService", remoteCreditService);
        ReflectionTestUtils.setField(service, "remoteMallService", remoteMallService);
        ReflectionTestUtils.setField(service, "encryptionKey", "0123456789abcdef");
        journey = new RemoteCreditJourneyVo();
        journey.setMallOrderNo("MO1");
        journey.setCustomerId(100L);
        when(remoteCreditService.getInstallmentJourney("MO1", 100L)).thenReturn(journey);
    }

    @Test
    void validImageIsEncryptedAndReturnsOnlyControlledReferenceAndHashes() {
        byte[] png = png();
        MockMultipartFile file = new MockMultipartFile("file", "ine.png", "image/png", png);
        RemoteInstallmentFile result = service.upload(file, "MO1", 100L, "DOCUMENT_FRONT", null);

        assertTrue(result.getEvidenceResourceRef().startsWith("oss://credit/identity/100/MO1/"));
        assertFalse(result.getEvidenceResourceRef().startsWith("http"));
        assertEquals(DigestUtil.sha256Hex(png), result.getEvidenceSha256());
        assertTrue(result.getDocumentHash().matches("[0-9a-f]{64}"));
        assertEquals(png.length, result.getSize());
        assertNotEquals(DigestUtil.sha256Hex(png), DigestUtil.sha256Hex(service.stored));
        assertFalse(Arrays.equals(png, service.stored));
        assertFalse(result.toString().contains("http"));
    }

    @Test
    void versionedJourneyStoresEvidenceUnderCreditCustomerNamespace() {
        journey.setCreditCustomerId(900L);
        RemoteInstallmentFile result = service.upload(new MockMultipartFile("file", png()), "MO1", 100L,
            "DOCUMENT_FRONT", null);

        assertTrue(result.getEvidenceResourceRef().startsWith("oss://credit/identity/900/MO1/"));
    }

    @Test
    void supplementEvidenceUsesDedicatedControlledPrefix() {
        RemoteCreditJourneyVo journey = new RemoteCreditJourneyVo();
        journey.setMallOrderNo("MO1");
        journey.setCustomerId(100L);
        RemoteInstallmentSupplementVo supplement = new RemoteInstallmentSupplementVo();
        supplement.setItemCode("INCOME");
        journey.setRequiredSupplements(java.util.List.of(supplement));
        when(remoteCreditService.getInstallmentJourney("MO1", 100L)).thenReturn(journey);
        RemoteInstallmentFile result = service.upload(new MockMultipartFile("file", "income.png", "image/png", png()),
            "MO1", 100L, "INCOME_DOCUMENT", null);
        assertTrue(result.getEvidenceResourceRef().startsWith("oss://credit/supplement/100/MO1/"));
        assertEquals("INCOME_DOCUMENT", result.getEvidenceType());
    }

    @Test
    void pendingDraftOwnerUploadsIdentityDocumentsUnderMallCustomerNamespace() {
        when(remoteCreditService.getInstallmentJourney("MO1", 100L)).thenReturn(null);
        when(remoteMallService.getInstallmentFileOwnership("MO1")).thenReturn(ownership("MO1", 100L));

        RemoteInstallmentFile result = service.upload(new MockMultipartFile("file", png()), "MO1", 100L,
            "DOCUMENT_FRONT", null);

        assertTrue(result.getEvidenceResourceRef().startsWith("oss://credit/identity/100/MO1/"));
        assertEquals(1, service.storeCalls);
    }

    @Test
    void pendingDraftUploadRejectsOtherCustomerAndNonIdentityEvidence() {
        when(remoteCreditService.getInstallmentJourney("MO1", 100L)).thenReturn(null);
        when(remoteMallService.getInstallmentFileOwnership("MO1")).thenReturn(ownership("MO1", 200L));
        assertThrows(ServiceException.class, () -> service.upload(new MockMultipartFile("file", png()), "MO1", 100L,
            "DOCUMENT_FRONT", null));

        when(remoteMallService.getInstallmentFileOwnership("MO1")).thenReturn(ownership("MO1", 100L));
        assertThrows(ServiceException.class, () -> service.upload(new MockMultipartFile("file", png()), "MO1", 100L,
            "SIGNATURE", null));
        assertThrows(ServiceException.class, () -> service.upload(new MockMultipartFile("file", png()), "MO1", 100L,
            "INCOME_DOCUMENT", null));
        assertEquals(0, service.storeCalls);
    }

    @Test
    void identityEvidenceReadAcceptsPendingDraftMallCustomerNamespace() {
        when(remoteMallService.getInstallmentFileOwnership("MO1")).thenReturn(ownership("MO1", 100L));
        ReflectionTestUtils.setField(service, "encryptionKey", "");
        ServiceException allowed = assertThrows(ServiceException.class,
            () -> service.readIdentityEvidence("oss://credit/identity/100/MO1/front.enc", 900L, "MO1"));
        assertEquals("未配置客户影像加密密钥", allowed.getMessage());

        ServiceException rejected = assertThrows(ServiceException.class,
            () -> service.readIdentityEvidence("oss://credit/identity/200/MO1/front.enc", 900L, "MO1"));
        assertEquals("身份证据引用不属于当前客户和订单", rejected.getMessage());
    }

    @Test
    void uploadValidationDistinguishesSizeAndEvidenceType() {
        ServiceException tooLarge = assertThrows(ServiceException.class, () -> service.upload(
            new MockMultipartFile("file", "large.jpg", "image/jpeg", new byte[5 * 1024 * 1024 + 1]),
            "MO1", 100L, "STAMP", null));
        assertEquals("影像文件不能超过5MB", tooLarge.getMessage());

        ServiceException invalidType = assertThrows(ServiceException.class, () -> service.upload(
            new MockMultipartFile("file", png()), "MO1", 100L, "UNKNOWN", null));
        assertEquals("证据类型不合法", invalidType.getMessage());
        assertEquals(0, service.storeCalls);
    }

    @Test
    void storeVehicleEvidenceUsesStoreNamespaceAndStoreEncryptionKey() {
        ReflectionTestUtils.setField(service, "storeEncryptionKey", "fedcba9876543210");
        when(remoteMallService.getStoreEvidenceFileOwnership("MO1")).thenReturn(ownership("MO1", 100L));
        byte[] png = png();

        RemoteInstallmentFile result = service.upload(
            new MockMultipartFile("file", "stamp.png", "image/png", png), "MO1", 100L, "STAMP", null);

        assertTrue(result.getEvidenceResourceRef().matches("oss://store/evidence/MO1/STAMP/[0-9a-f]{32}\\.enc"));
        assertEquals("STAMP", result.getEvidenceType());
        assertEquals(DigestUtil.sha256Hex(png), result.getEvidenceSha256());
        assertTrue(service.storedKey.startsWith("store/evidence/MO1/STAMP/"));
        assertNotEquals(DigestUtil.sha256Hex(png), DigestUtil.sha256Hex(service.stored));
        Mockito.verify(remoteCreditService, Mockito.never()).getInstallmentJourney(Mockito.anyString(), Mockito.anyLong());
        Mockito.verify(remoteMallService, Mockito.never()).getInstallmentFileOwnership(Mockito.anyString());
    }

    @Test
    void storeVehicleEvidenceRejectsOtherCustomerAndMissingStoreKey() {
        when(remoteMallService.getStoreEvidenceFileOwnership("MO1")).thenReturn(ownership("MO1", 200L));
        assertThrows(ServiceException.class, () -> service.upload(
            new MockMultipartFile("file", "stamp.png", "image/png", png()), "MO1", 100L, "STAMP", null));

        when(remoteMallService.getStoreEvidenceFileOwnership("MO1")).thenReturn(ownership("MO1", 100L));
        ReflectionTestUtils.setField(service, "storeEncryptionKey", "");
        ServiceException missingKey = assertThrows(ServiceException.class, () -> service.upload(
            new MockMultipartFile("file", "front.png", "image/png", png()), "MO1", 100L, "FRONT", null));
        assertEquals("未配置门店影像加密密钥", missingKey.getMessage());
        assertEquals(0, service.storeCalls);
    }

    @Test
    void crossCustomerOwnershipAndFakeImageAreRejectedBeforeStorage() {
        assertThrows(ServiceException.class,
            () -> service.upload(new MockMultipartFile("file", png()), "MO1", 200L, "DOCUMENT_FRONT", null));
        assertThrows(ServiceException.class, () -> service.upload(new MockMultipartFile("file", "x.png", "image/png",
            "not-an-image".getBytes(StandardCharsets.UTF_8)), "MO1", 100L, "DOCUMENT_FRONT", null));
        assertEquals(0, service.storeCalls);
    }

    @Test
    void supplementTypesUseExplicitControlledAreaAndRequireActiveSupplement() {
        assertThrows(ServiceException.class,
            () -> service.upload(new MockMultipartFile("file", png()), "MO1", 100L, "INCOME_DOCUMENT", null));
        RemoteInstallmentSupplementVo supplement = new RemoteInstallmentSupplementVo();
        supplement.setItemCode("INCOME");
        journey.setRequiredSupplements(List.of(supplement));
        List<String> types = List.of("INCOME_DOCUMENT", "IDENTITY_DOCUMENT", "ADDRESS_DOCUMENT",
            "EMPLOYMENT_DOCUMENT", "OTHER_SUPPLEMENT");

        for (String type : types) {
            RemoteInstallmentFile result = service.upload(new MockMultipartFile("file", png()), "MO1", 100L,
                type, null);
            assertTrue(result.getEvidenceResourceRef().startsWith("oss://credit/supplement/100/MO1/"));
            assertEquals(type, result.getEvidenceType());
        }
        assertEquals(types.size(), service.storeCalls);
        assertFalse(service.storedKey.contains("INCOME_DOCUMENT"));
    }

    @Test
    void missingEncryptionKeyCannotStorePlaintext() {
        ReflectionTestUtils.setField(service, "encryptionKey", "");
        assertThrows(ServiceException.class,
            () -> service.upload(new MockMultipartFile("file", png()), "MO1", 100L, "DOCUMENT_FRONT", null));
        assertEquals(0, service.storeCalls);
    }

    private static RemoteInstallmentFileOwnershipVo ownership(String orderNo, Long customerUserId) {
        RemoteInstallmentFileOwnershipVo ownership = new RemoteInstallmentFileOwnershipVo();
        ownership.setMallOrderNo(orderNo);
        ownership.setCustomerUserId(customerUserId);
        return ownership;
    }

    private static byte[] png() {
        byte[] signature = new byte[] {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a};
        byte[] content = "offline-image-content".getBytes(StandardCharsets.UTF_8);
        byte[] result = Arrays.copyOf(signature, signature.length + content.length);
        System.arraycopy(content, 0, result, signature.length, content.length);
        return result;
    }

    static class CapturingFileService extends AppInstallmentFileService {
        private byte[] stored;
        private String storedKey;
        private int storeCalls;

        @Override
        protected void store(String key, byte[] encrypted) {
            this.storeCalls++;
            this.storedKey = key;
            this.stored = encrypted;
        }
    }
}

package com.folypay.resource.store;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.mall.api.RemoteStoreEmployeeService;
import com.folypay.mall.api.domain.store.RemoteStoreUploadSessionVo;
import com.folypay.resource.api.domain.store.RemoteStoreEvidenceFile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StoreEvidenceFileServiceTest {
    @Mock
    private RemoteStoreEmployeeService remoteService;
    private CapturingFileService service;

    @BeforeEach
    void setUp() {
        service = new CapturingFileService();
        ReflectionTestUtils.setField(service, "remoteStoreEmployeeService", remoteService);
        ReflectionTestUtils.setField(service, "encryptionKey", "1234567890123456");
    }

    @Test
    void uploadRequiresBoundSessionAndStoresOnlyCiphertext() throws Exception {
        RemoteStoreUploadSessionVo session = new RemoteStoreUploadSessionVo();
        session.setValid(true);
        session.setOrderNo("MO1");
        session.setActions(Set.of("FILE_UPLOAD"));
        when(remoteService.validateUploadSession("session", "MO1", "FILE_UPLOAD")).thenReturn(session);
        byte[] png = {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 1, 2, 3};
        MockMultipartFile file = new MockMultipartFile("file", "evidence.png", "image/png", png);
        RemoteStoreEvidenceFile result = service.upload(file, "session", "MO1", "STAMP");
        assertTrue(result.getResourceRef().startsWith("oss://store/evidence/MO1/"));
        assertNotEquals(new String(png, StandardCharsets.ISO_8859_1),
            new String(service.stored, StandardCharsets.ISO_8859_1));
        assertEquals(java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
            .digest(png)), result.getSha256());
    }

    @Test
    void invalidSessionAndCrossOrderUrlAreRejectedWithoutOssAccess() {
        when(remoteService.validateUploadSession("bad", "MO1", "FILE_UPLOAD"))
            .thenReturn(new RemoteStoreUploadSessionVo());
        assertThrows(ServiceException.class, () -> service.upload(null, "bad", "MO1", "STAMP"));

        RemoteStoreUploadSessionVo session = new RemoteStoreUploadSessionVo();
        session.setValid(true);
        when(remoteService.validateUploadSession("session", "MO1", "FILE_READ")).thenReturn(session);
        assertThrows(ServiceException.class, () -> service.createTemporaryUrl("session", "MO1",
            "oss://store/evidence/OTHER/private.enc"));
        assertThrows(ServiceException.class, () -> service.createWorkbenchTemporaryUrl(10L, 2L, "MO1",
            "oss://store/evidence/MO1/private.enc"));
    }

    private static class CapturingFileService extends StoreEvidenceFileService {
        private byte[] stored;

        @Override
        protected void store(String key, byte[] encrypted) {
            this.stored = encrypted;
        }
    }
}

package com.folypay.credit.service.impl;

import cn.hutool.crypto.digest.HMac;
import cn.hutool.crypto.digest.HmacAlgorithm;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.common.mybatis.core.mapper.LambdaCrudChainWrapper;
import com.folypay.credit.api.domain.apply.RemoteBehaviorUpload;
import com.folypay.credit.api.domain.apply.RemoteBehaviorUploadResult;
import com.folypay.credit.config.properties.CreditBehaviorProperties;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditCustomerBehavior;
import com.folypay.credit.domain.CreditCustomerBehaviorItem;
import com.folypay.credit.domain.CustomerInfo;
import com.folypay.credit.domain.vo.CreditApplyVo;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditCustomerBehaviorItemMapper;
import com.folypay.credit.mapper.CreditCustomerBehaviorMapper;
import com.folypay.credit.mapper.CustomerInfoMapper;
import com.folypay.credit.service.ICreditConsentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * 行为数据上传单元测试(上传前校验/加密写存储/哈希索引/摘要)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@ExtendWith(MockitoExtension.class)
class CreditBehaviorServiceImplTest {

    private static final String FILE_KEY = "0123456789abcdef0123456789abcdef";
    private static final String HASH_KEY = "unit-test-hash-key";

    @Mock
    private CreditApplyMapper applyMapper;
    @Mock
    private CustomerInfoMapper customerInfoMapper;
    @Mock
    private CreditCustomerBehaviorMapper behaviorMapper;
    @Mock
    private CreditCustomerBehaviorItemMapper behaviorItemMapper;
    @Mock
    private ICreditConsentService consentService;
    @Mock
    private LambdaCrudChainWrapper<CreditApply, CreditApplyVo> applyWrapper;

    private CreditBehaviorProperties properties;
    private CreditBehaviorServiceImpl service;

    @BeforeEach
    void setup() {
        properties = new CreditBehaviorProperties();
        properties.getCollectSwitches().put("CONTACT_BOOK", true);
        properties.getConsentTypes().put("CONTACT_BOOK", "CONTACT_BOOK");
        properties.setFileEncryptKey(FILE_KEY);
        properties.setHashKey(HASH_KEY);
        properties.setHashKeyVersion("v1");
        service = Mockito.spy(new CreditBehaviorServiceImpl(applyMapper, customerInfoMapper, behaviorMapper,
            behaviorItemMapper, consentService, properties, new JsonMapper()));
    }

    private static final String CONTACTS = "[{\"name\":\"Ana\",\"phone\":\"+525500000001\"},{\"phone\":\"+525500000001\"},{\"phone\":\"+525500000002\"}]";

    private RemoteBehaviorUpload request() {
        RemoteBehaviorUpload request = new RemoteBehaviorUpload();
        request.setApplyNo("CA1");
        request.setBehaviorType("CONTACT_BOOK");
        request.setConsentId(9L);
        request.setData(CONTACTS.getBytes(StandardCharsets.UTF_8));
        request.setSource("APP");
        return request;
    }

    private void stubApply(CreditApply apply) {
        when(applyMapper.lambda()).thenReturn(applyWrapper);
        when(applyWrapper.eq(any(), any())).thenReturn(applyWrapper);
        when(applyWrapper.one()).thenReturn(apply);
    }

    private CreditApply apply() {
        CreditApply apply = new CreditApply();
        apply.setApplyId(1L);
        apply.setApplyNo("CA1");
        apply.setCustomerId(100L);
        return apply;
    }

    @Test
    void testUpload_ApplyNotFound() {
        stubApply(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.upload(request()));
        assertTrue(ex.getMessage().contains("授信申请不存在"));
        verify(service, never()).storeEncryptedFile(anyString(), any());
        verify(behaviorMapper, never()).insert(any(CreditCustomerBehavior.class));
        verify(behaviorItemMapper, never()).insertBatch(any(Collection.class));
    }

    @Test
    void testUpload_SwitchOff() {
        properties.getCollectSwitches().put("CONTACT_BOOK", false);
        stubApply(apply());
        ServiceException ex = assertThrows(ServiceException.class, () -> service.upload(request()));
        assertTrue(ex.getMessage().contains("未开放采集"));
        verify(consentService, never()).requireValidConsent(any(), any(), any());
        verify(service, never()).storeEncryptedFile(anyString(), any());
        verify(behaviorMapper, never()).insert(any(CreditCustomerBehavior.class));
    }

    @Test
    void testUpload_ConsentInvalid() {
        stubApply(apply());
        doThrow(new ServiceException("授权已撤回")).when(consentService).requireValidConsent(9L, 1L, "CONTACT_BOOK");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.upload(request()));
        assertEquals("授权已撤回", ex.getMessage());
        // 拒绝即不落库: 不写文件, 不写摘要与索引
        verify(service, never()).storeEncryptedFile(anyString(), any());
        verify(behaviorMapper, never()).insert(any(CreditCustomerBehavior.class));
        verify(behaviorItemMapper, never()).insertBatch(any(Collection.class));
    }

    @Test
    void testUpload_MissingConsentTypeOrKey() {
        stubApply(apply());
        properties.getConsentTypes().clear();
        assertThrows(ServiceException.class, () -> service.upload(request()));
        properties.getConsentTypes().put("CONTACT_BOOK", "CONTACT_BOOK");
        properties.setHashKey(null);
        assertThrows(ServiceException.class, () -> service.upload(request()));
        verify(service, never()).storeEncryptedFile(anyString(), any());
    }

    @Test
    void testUpload_Success() {
        stubApply(apply());
        CustomerInfo customerInfo = new CustomerInfo();
        customerInfo.setDocumentType("INE");
        customerInfo.setDocumentNumber("INE123");
        customerInfo.setCustomerName("Juan Perez");
        when(customerInfoMapper.selectById(100L)).thenReturn(customerInfo);
        doReturn("https://oss/credit/behavior/1.enc").when(service).storeEncryptedFile(anyString(), any());

        RemoteBehaviorUploadResult result = service.upload(request());

        verify(consentService).requireValidConsent(9L, 1L, "CONTACT_BOOK");
        assertEquals("https://oss/credit/behavior/1.enc", result.getFileUrl());
        assertEquals(1L, result.getApplyId());
        assertEquals("CONTACT_BOOK", result.getBehaviorType());
        assertEquals(3, result.getRecordCount());
        assertEquals(3, result.getHashCount());

        // 加密文件: 按申请与类型归档, 内容为密文且不含手机号明文
        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<byte[]> bytesCaptor = ArgumentCaptor.forClass(byte[].class);
        verify(service).storeEncryptedFile(keyCaptor.capture(), bytesCaptor.capture());
        assertTrue(keyCaptor.getValue().startsWith("credit/behavior/1/CONTACT_BOOK/"));
        String stored = new String(bytesCaptor.getValue(), StandardCharsets.UTF_8);
        assertFalse(stored.contains("+525500000001"));
        assertArrayEquals(CONTACTS.getBytes(StandardCharsets.UTF_8),
            CreditBehaviorServiceImpl.decrypt(bytesCaptor.getValue(), FILE_KEY));

        // 摘要
        ArgumentCaptor<CreditCustomerBehavior> behaviorCaptor = ArgumentCaptor.forClass(CreditCustomerBehavior.class);
        verify(behaviorMapper).insert(behaviorCaptor.capture());
        CreditCustomerBehavior behavior = behaviorCaptor.getValue();
        assertEquals(1L, behavior.getApplyId());
        assertEquals(100L, behavior.getCustomerId());
        assertEquals("INE123", behavior.getDocumentNumber());
        assertEquals(3, behavior.getRecordCount());
        assertEquals(9L, behavior.getConsentId());
        assertEquals("APP", behavior.getSource());
        assertEquals("https://oss/credit/behavior/1.enc", behavior.getFileUrl());
        assertEquals(keyCaptor.getValue(), behavior.getFileKey());
        assertEquals(bytesCaptor.getValue().length, behavior.getFileSize());
        assertEquals(64, behavior.getFileHash().length());

        // 哈希索引: 同一手机号哈希一致, 不含明文, 记录密钥版本
        ArgumentCaptor<Collection<CreditCustomerBehaviorItem>> itemsCaptor = ArgumentCaptor.forClass(Collection.class);
        verify(behaviorItemMapper).insertBatch(itemsCaptor.capture());
        List<CreditCustomerBehaviorItem> items = List.copyOf(itemsCaptor.getValue());
        assertEquals(3, items.size());
        assertEquals(items.get(0).getHashValue(), items.get(1).getHashValue());
        assertNotEquals(items.get(0).getHashValue(), items.get(2).getHashValue());
        String expected = new HMac(HmacAlgorithm.HmacSHA256, HASH_KEY.getBytes(StandardCharsets.UTF_8))
            .digestHex("+525500000001");
        assertEquals(expected, items.get(0).getHashValue());
        assertEquals("PHONE", items.get(0).getHashType());
        assertEquals("v1", items.get(0).getKeyVersion());
        assertEquals(1L, items.get(0).getApplyId());
        assertEquals(100L, items.get(0).getCustomerId());
        for (CreditCustomerBehaviorItem item : items) {
            assertFalse(item.getHashValue().contains("+52"));
            assertEquals(64, item.getHashValue().length());
        }
    }

    @Test
    void testUpload_PersistFailureDeletesFile() {
        stubApply(apply());
        doReturn("https://oss/x.enc").when(service).storeEncryptedFile(anyString(), any());
        doNothing().when(service).deleteEncryptedFile(anyString());
        when(behaviorMapper.insert(any(CreditCustomerBehavior.class))).thenThrow(new RuntimeException("db down"));
        assertThrows(RuntimeException.class, () -> service.upload(request()));
        // 持久化失败时不留下孤儿文件
        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(service).deleteEncryptedFile(keyCaptor.capture());
        assertTrue(keyCaptor.getValue().startsWith("credit/behavior/1/CONTACT_BOOK/"));
        verify(behaviorItemMapper, never()).insertBatch(any(Collection.class));
    }

    @Test
    void testUpload_InvalidFileFormat() {
        stubApply(apply());
        RemoteBehaviorUpload request = request();
        request.setData("{\"phone\":\"x\"}".getBytes(StandardCharsets.UTF_8));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.upload(request));
        assertTrue(ex.getMessage().contains("JSON数组"));
        verify(service, never()).storeEncryptedFile(anyString(), any());
    }

    @Test
    void testLocationGridHash() {
        properties.getCollectSwitches().put("LOCATION_HISTORY", true);
        properties.getConsentTypes().put("LOCATION_HISTORY", "LOCATION_DATA");
        stubApply(apply());
        RemoteBehaviorUpload request = request();
        request.setBehaviorType("LOCATION_HISTORY");
        request.setData("[{\"lat\":19.43261,\"lng\":-99.13321},{\"lat\":\"x\",\"lng\":1}]".getBytes(StandardCharsets.UTF_8));
        doReturn("https://oss/loc.enc").when(service).storeEncryptedFile(anyString(), any());

        service.upload(request);

        verify(consentService).requireValidConsent(9L, 1L, "LOCATION_DATA");
        ArgumentCaptor<Collection<CreditCustomerBehaviorItem>> itemsCaptor = ArgumentCaptor.forClass(Collection.class);
        verify(behaviorItemMapper).insertBatch(itemsCaptor.capture());
        assertEquals(1, itemsCaptor.getValue().size());
        CreditCustomerBehaviorItem item = itemsCaptor.getValue().iterator().next();
        assertEquals("LOCATION_GRID", item.getHashType());
        String expected = new HMac(HmacAlgorithm.HmacSHA256, HASH_KEY.getBytes(StandardCharsets.UTF_8)).digestHex("19.433,-99.133");
        assertEquals(expected, item.getHashValue());
    }

    @Test
    void testEncryptionFailureDoesNotLeakSensitiveConfiguration() {
        String secret = "invalid-secret-key-visible";
        ServiceException error = assertThrows(ServiceException.class, () -> ReflectionTestUtils.invokeMethod(
            service, "encrypt", CONTACTS.getBytes(StandardCharsets.UTF_8), secret));

        assertFalse(error.getMessage().contains(secret));
        assertEquals("行为数据加密配置或处理失败", error.getMessage());
    }

    @Test
    void testDecryptRoundTrip() {
        byte[] raw = "[{\"phone\":\"+525500000003\"}]".getBytes(StandardCharsets.UTF_8);
        String base64 = java.util.Base64.getEncoder().encodeToString(raw);
        byte[] encrypted = EncryptUtils.encryptByAesHex(base64, FILE_KEY).getBytes(StandardCharsets.UTF_8);
        assertArrayEquals(raw, CreditBehaviorServiceImpl.decrypt(encrypted, FILE_KEY));
        assertNotEquals(new String(raw, StandardCharsets.UTF_8), new String(encrypted, StandardCharsets.UTF_8));
        assertThrows(Exception.class, () -> CreditBehaviorServiceImpl.decrypt(encrypted, "87654321876543218765432187654321"));
    }

}

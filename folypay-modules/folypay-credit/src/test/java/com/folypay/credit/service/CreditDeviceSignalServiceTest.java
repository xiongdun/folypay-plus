package com.folypay.credit.service;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.credit.admin.controller.CreditCustomerAdminController;
import com.folypay.credit.api.domain.apply.DeviceInfo;
import com.folypay.credit.config.properties.CreditDeviceProperties;
import com.folypay.credit.controller.CreditIntakeController;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditCustomerDevice;
import com.folypay.credit.domain.vo.CreditDeviceViewVo;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditCustomerDeviceMapper;
import com.folypay.credit.mapper.CustomerInfoMapper;
import com.folypay.credit.service.impl.CreditDeviceSignalServiceImpl;
import com.folypay.common.log.annotation.Log;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("设备指纹与环境信号接收、去重、存储和脱敏查询")
class CreditDeviceSignalServiceTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private CreditApplyMapper applyMapper;
    private CreditCustomerDeviceMapper deviceMapper;
    private CustomerInfoMapper customerInfoMapper;
    private CreditDeviceProperties properties;
    private CreditDeviceSignalServiceImpl service;

    @BeforeEach
    void setUp() {
        applyMapper = mock(CreditApplyMapper.class);
        deviceMapper = mock(CreditCustomerDeviceMapper.class);
        customerInfoMapper = mock(CustomerInfoMapper.class);
        properties = new CreditDeviceProperties();
        properties.setEnabled(true);
        properties.setProvider("SDK");
        properties.setHashKey("env-device-hash-key");
        properties.setHashKeyVersion("v1");
        properties.setRequiredSdkVersion("1.2.0");
        properties.setRequireRecaptureOnMissing(true);
        service = new CreditDeviceSignalServiceImpl(applyMapper, deviceMapper, customerInfoMapper,
            properties, jsonMapper);
        CreditApply apply = new CreditApply();
        apply.setApplyId(1L);
        apply.setApplyNo("CA1");
        apply.setCustomerId(10L);
        when(applyMapper.selectByApplyNo("CA1")).thenReturn(apply);
    }

    @Test
    @DisplayName("高风险设备保存标识哈希、环境风险标记、采集版本与摘要")
    void shouldSaveHighRiskDeviceWithHashedIdentifierAndRiskSummary() {
        DeviceInfo info = new DeviceInfo();
        info.setDeviceId("DEVICE-RAW-001");
        info.setBrand("Xiaomi");
        info.setModel("MI 13");
        info.setRooted(true);
        info.setEmulator(true);
        info.setTampered(true);
        info.setHook(true);
        info.setProxy(true);
        info.setSensorConsistent(false);
        info.setCaptureVersion("1.5.0");
        info.setCaptureSource("SDK");
        info.setInstallTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        info.setLastActiveTime(LocalDateTime.of(2026, 12, 20, 0, 0));
        when(deviceMapper.selectByApplyId(1L)).thenReturn(List.of());
        when(deviceMapper.insert(any(CreditCustomerDevice.class))).thenReturn(1);

        CreditCustomerDevice saved = service.receive("CA1", info);

        ArgumentCaptor<CreditCustomerDevice> captor = ArgumentCaptor.forClass(CreditCustomerDevice.class);
        verify(deviceMapper).insert(captor.capture());
        CreditCustomerDevice entity = captor.getValue();
        assertAll(
            () -> assertEquals(1L, entity.getApplyId()),
            () -> assertEquals(10L, entity.getCustomerId()),
            () -> assertEquals(64, entity.getDeviceHash().length()),
            () -> assertFalse(entity.getDeviceHash().contains("DEVICE-RAW-001")),
            () -> assertEquals("1", entity.getRooted()),
            () -> assertEquals("1", entity.getEmulator()),
            () -> assertEquals("1", entity.getProxyFlag()),
            () -> assertEquals("N", entity.getSensorConsistent()),
            () -> assertEquals("1.5.0", entity.getCaptureVersion()),
            () -> assertEquals("", entity.getMissingReason()),
            () -> assertTrue(entity.getDeviceRiskSummary().contains("\"riskLevel\":\"HIGH\"")),
            () -> assertTrue(entity.getDeviceRiskSummary().contains("\"tampered\":true")),
            () -> assertTrue(entity.getDeviceRiskSummary().contains("\"hook\":true")),
            () -> assertTrue(entity.getDeviceRiskSummary().contains("\"captureSource\":\"SDK\"")),
            () -> assertTrue(entity.getDeviceRiskSummary().contains("\"hashKeyVersion\":\"v1\"")),
            () -> assertFalse(entity.getDeviceRiskSummary().contains("DEVICE-RAW-001")),
            () -> assertEquals(entity.getDeviceHash(), saved.getDeviceHash())
        );
    }

    @Test
    @DisplayName("同申请同设备重复上报幂等更新，不重复插入")
    void shouldDeduplicateSameDeviceForSameApply() {
        DeviceInfo first = new DeviceInfo();
        first.setDeviceId("DEVICE-DUP");
        first.setCaptureVersion("1.5.0");
        when(deviceMapper.selectByApplyId(1L)).thenReturn(List.of());
        when(deviceMapper.insert(any(CreditCustomerDevice.class))).thenReturn(1);
        CreditCustomerDevice saved = service.receive("CA1", first);
        saved.setId(5L);
        clearInvocations(deviceMapper);

        DeviceInfo info = new DeviceInfo();
        info.setDeviceId("DEVICE-DUP");
        info.setRooted(true);
        info.setCaptureVersion("1.5.0");
        when(deviceMapper.selectByApplyId(1L)).thenReturn(List.of(saved));
        when(deviceMapper.updateById(any(CreditCustomerDevice.class))).thenReturn(1);
        CreditCustomerDevice updated = service.receive("CA1", info);

        verify(deviceMapper, never()).insert(any(CreditCustomerDevice.class));
        verify(deviceMapper).updateById(any(CreditCustomerDevice.class));
        assertEquals(5L, updated.getId());
        assertEquals(saved.getDeviceHash(), updated.getDeviceHash());
    }

    @Test
    @DisplayName("设备标识缺失记录缺失原因且不生成虚假哈希")
    void shouldRecordMissingReasonWithoutFabricatingIdentifier() {
        DeviceInfo info = new DeviceInfo();
        info.setBrand("HUAWEI");
        info.setCaptureVersion("1.5.0");
        when(deviceMapper.selectByApplyId(1L)).thenReturn(List.of());
        when(deviceMapper.insert(any(CreditCustomerDevice.class))).thenReturn(1);

        CreditCustomerDevice saved = service.receive("CA1", info);

        assertAll(
            () -> assertEquals("", saved.getDeviceHash()),
            () -> assertEquals("DEVICE_ID_MISSING", saved.getMissingReason()),
            () -> assertTrue(saved.getDeviceRiskSummary().contains("\"hasDeviceHash\":false")),
            () -> assertTrue(saved.getDeviceRiskSummary().contains("\"riskLevel\":\"MEDIUM\""))
        );
        when(deviceMapper.selectByApplyId(1L)).thenReturn(List.of(saved));
        List<CreditDeviceViewVo> views = service.queryByApplyNo("CA1");
        assertEquals(1, views.size());
        assertTrue(views.getFirst().isRequireRecapture());
        assertEquals("MEDIUM", views.getFirst().getRiskLevel());
    }

    @Test
    @DisplayName("仅含浏览器可采集基础字段的设备上报不伪造未知环境检测结论")
    void shouldPreserveUnknownEnvironmentFlagsForBasicH5Device() {
        DeviceInfo info = new DeviceInfo();
        info.setDeviceId("H5-DEVICE-001");
        info.setOs("Android");
        info.setOsVersion("14");
        info.setNetworkType("wifi");
        info.setCaptureVersion("1.5.0");
        info.setCaptureSource("H5");
        when(deviceMapper.selectByApplyId(1L)).thenReturn(List.of());
        when(deviceMapper.insert(any(CreditCustomerDevice.class))).thenReturn(1);

        CreditCustomerDevice saved = service.receive("CA1", info);

        assertAll(
            () -> assertEquals("", saved.getRooted()),
            () -> assertEquals("", saved.getEmulator()),
            () -> assertEquals("", saved.getProxyFlag()),
            () -> assertEquals("", saved.getSensorConsistent()),
            () -> assertFalse(saved.getDeviceRiskSummary().contains("\"rooted\":false")),
            () -> assertFalse(saved.getDeviceRiskSummary().contains("\"sensorConsistent\":true")),
            () -> assertTrue(saved.getDeviceRiskSummary().contains("\"riskLevel\":\"UNKNOWN\"")),
            () -> assertTrue(saved.getDeviceRiskSummary().contains("\"captureSource\":\"H5\""))
        );
    }

    @Test
    @DisplayName("采集组件版本低于最低要求记录版本不受支持")
    void shouldRejectUnsupportedCaptureVersion() {
        DeviceInfo info = new DeviceInfo();
        info.setDeviceId("DEVICE-OLD");
        info.setCaptureVersion("1.0.0");
        when(deviceMapper.selectByApplyId(1L)).thenReturn(List.of());
        when(deviceMapper.insert(any(CreditCustomerDevice.class))).thenReturn(1);

        CreditCustomerDevice saved = service.receive("CA1", info);

        assertEquals("", saved.getDeviceHash());
        assertEquals("CAPTURE_VERSION_UNSUPPORTED", saved.getMissingReason());
        assertEquals("1.0.0", saved.getCaptureVersion());
    }

    @Test
    @DisplayName("设备查询仅返回脱敏标识、IP 与哈希，不暴露原始敏感值")
    void shouldReturnDesensitizedViewWithoutRawIdentifiers() {
        CreditCustomerDevice entity = new CreditCustomerDevice();
        entity.setId(7L);
        entity.setApplyId(1L);
        entity.setCustomerId(10L);
        entity.setDeviceId("RAW-DEVICE-IDENTIFIER-9988");
        entity.setDeviceHash("abcdef1234567890abcdef1234567890abcdef1234567890abcdef1234567890");
        entity.setIp("192.168.10.25");
        entity.setCaptureVersion("1.5.0");
        entity.setSensorConsistent("Y");
        entity.setDeviceRiskSummary("{\"riskLevel\":\"LOW\",\"highRisk\":false}");
        when(deviceMapper.selectByApplyId(1L)).thenReturn(List.of(entity));

        CreditDeviceViewVo view = service.queryByApplyNo("CA1").getFirst();

        assertAll(
            () -> assertFalse(view.getDeviceIdMasked().contains("RAW-DEVICE-IDENTIFIER-9988")),
            () -> assertFalse(view.getDeviceHashMasked().contains(entity.getDeviceHash())),
            () -> assertFalse(view.getIpMasked().contains("192.168.10.25")),
            () -> assertTrue(view.getDeviceIdMasked().contains("*")),
            () -> assertTrue(view.getDeviceHashMasked().contains("*")),
            () -> assertTrue(view.getIpMasked().contains("*")),
            () -> assertFalse(view.isHighRisk()),
            () -> assertEquals("LOW", view.getRiskLevel()),
            () -> assertFalse(view.toString().contains("RAW-DEVICE-IDENTIFIER-9988")),
            () -> assertFalse(view.toString().contains("192.168.10.25"))
        );
    }

    @Test
    @DisplayName("设备查询管理接口受权限保护，接收接口记录操作日志")
    void shouldEnforcePermissionsAndOperationLog() throws Exception {
        Method adminQuery = CreditCustomerAdminController.class.getMethod("devices", String.class);
        SaCheckPermission permission = adminQuery.getAnnotation(SaCheckPermission.class);
        assertNotNull(permission);
        assertEquals("credit:customer:query", permission.value()[0]);
        Method receive = CreditIntakeController.class.getMethod("receiveDevice", String.class, DeviceInfo.class);
        assertNotNull(receive.getAnnotation(Log.class));
        assertNotNull(CreditIntakeController.class.getDeclaredField("deviceSignalService"));
    }
}

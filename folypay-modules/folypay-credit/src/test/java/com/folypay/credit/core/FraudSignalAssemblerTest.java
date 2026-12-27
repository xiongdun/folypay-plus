package com.folypay.credit.core;

import com.folypay.credit.api.domain.RemoteIdentityOcrFieldVo;
import com.folypay.credit.api.domain.RemoteIdentityVerificationVo;
import com.folypay.credit.api.domain.apply.CustomerBasicInfo;
import com.folypay.credit.api.domain.apply.DeviceInfo;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditBehaviorEvent;
import com.folypay.credit.domain.CreditCustomer;
import com.folypay.credit.domain.CreditCustomerDevice;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditBehaviorEventMapper;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditCustomerDeviceMapper;
import com.folypay.credit.mapper.CreditCustomerMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.credit.mapper.CustomerInfoMapper;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.mapper.RepayScheduleMapper;
import com.folypay.credit.service.IIdentityVerificationService;
import com.folypay.risk.api.domain.FraudSignalCodes;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("授信进件反欺诈入口信号装配")
class FraudSignalAssemblerTest {

    private final CustomerInfoMapper customerInfoMapper = mock(CustomerInfoMapper.class);
    private final CreditCustomerMapper customerMapper = mock(CreditCustomerMapper.class);
    private final CreditCustomerDeviceMapper deviceMapper = mock(CreditCustomerDeviceMapper.class);
    private final CreditBehaviorEventMapper behaviorEventMapper = mock(CreditBehaviorEventMapper.class);
    private final CreditApplyMapper applyMapper = mock(CreditApplyMapper.class);
    private final LoanContractMapper loanContractMapper = mock(LoanContractMapper.class);
    private final RepayScheduleMapper repayScheduleMapper = mock(RepayScheduleMapper.class);
    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final FraudSignalAssembler assembler = new FraudSignalAssembler(customerInfoMapper, customerMapper,
        deviceMapper, behaviorEventMapper, applyMapper, loanContractMapper, repayScheduleMapper, jsonMapper);

    @Test
    @DisplayName("核身供应商、阈值版本、生物核验失败边界与三源不一致字段编码进入快照且不含明文")
    void shouldAssembleKycSignalsWithoutPlaintextSensitiveValues() {
        IIdentityVerificationService identityService = mock(IIdentityVerificationService.class);
        assembler.identityVerificationService = identityService;
        when(identityService.listHistory(any(), any(), any())).thenReturn(List.of(
            verification("OCR", "PASS", new BigDecimal("0.96"), "KYNECT", "KYNECT-THRESHOLD-V1",
                List.of(ocrField("customerName", "JUAN PEREZ GOMEZ"),
                    ocrField("documentNumber", "ABCD010101HDFXYZ09"),
                    ocrField("curp", "PEGJ900101HDFRRN09"))),
            verification("FACE_MATCH", "PASS", new BigDecimal("92"), "KYNECT", "KYNECT-THRESHOLD-V1", List.of()),
            verification("LIVENESS", "REJECT", new BigDecimal("60"), "KYNECT", "KYNECT-THRESHOLD-V1", List.of()),
            verification("FACE_MATCH", "PENDING_REVIEW", new BigDecimal("78"), "KYNECT",
                "KYNECT-THRESHOLD-V1", List.of())));
        RemoteApplyMessage message = new RemoteApplyMessage();
        CustomerBasicInfo customerInfo = new CustomerBasicInfo();
        customerInfo.setCustomerName("JUAN PEREZ");
        customerInfo.setDocumentNumber("ABCD010101HDFXYZ09");
        customerInfo.setCurp("PEGJ900101HDFRRN09");
        message.setCustomerInfo(customerInfo);
        CreditApply apply = apply();
        apply.setMallOrderNo("MALL-1");

        Map<String, Object> signals = assembler.assemble(apply, message, product(new BigDecimal("10000")));

        String serialized = signals.toString();
        assertAll(
            () -> assertEquals(true, signals.get(FraudSignalCodes.IDENTITY_MISMATCH_FLAG)),
            () -> assertTrue(signals.get(FraudSignalCodes.IDENTITY_MISMATCH_FIELDS).toString().contains("NAME")),
            () -> assertFalse(signals.get(FraudSignalCodes.IDENTITY_MISMATCH_FIELDS).toString().contains("DOCUMENT")),
            () -> assertEquals("OCR,CUSTOMER_PROFILE", signals.get(FraudSignalCodes.IDENTITY_MISMATCH_SOURCES)),
            () -> assertEquals("KYNECT", signals.get(FraudSignalCodes.KYC_PROVIDER)),
            () -> assertEquals("KYNECT-THRESHOLD-V1", signals.get(FraudSignalCodes.KYC_THRESHOLD_VERSION)),
            () -> assertEquals(0, new BigDecimal("78").compareTo(
                (BigDecimal) signals.get(FraudSignalCodes.FACE_MATCH_SCORE))),
            () -> assertEquals(0, new BigDecimal("60").compareTo(
                (BigDecimal) signals.get(FraudSignalCodes.LIVENESS_SCORE))),
            () -> assertEquals(true, signals.get(FraudSignalCodes.FACE_VERIFICATION_FAILED)),
            () -> assertEquals(true, signals.get(FraudSignalCodes.FACE_VERIFICATION_BOUNDARY)),
            () -> assertEquals(0L, signals.get(FraudSignalCodes.IDENTITY_HISTORY_FRAUD_COUNT)),
            () -> assertFalse(serialized.contains("JUAN")),
            () -> assertFalse(serialized.contains("ABCD010101HDFXYZ09")),
            () -> assertFalse(serialized.contains("PEGJ900101HDFRRN09"))
        );
    }

    @Test
    @DisplayName("设备环境异常与消息信号合并输出，保留设备指纹快照语义")
    void shouldAssembleDeviceEnvironmentRiskSignals() {
        CreditCustomerDevice device = new CreditCustomerDevice();
        device.setApplyId(1L);
        device.setRooted("Y");
        device.setEmulator("N");
        device.setProxyFlag("N");
        device.setSensorConsistent("N");
        device.setDeviceRiskSummary("{\"riskLevel\":\"HIGH\",\"highRisk\":true,\"rooted\":true,"
            + "\"emulator\":false,\"tampered\":true,\"hook\":false,\"proxy\":false,"
            + "\"sensorConsistent\":false}");
        when(deviceMapper.selectByApplyId(1L)).thenReturn(List.of(device));
        RemoteApplyMessage message = new RemoteApplyMessage();
        DeviceInfo messageDevice = new DeviceInfo();
        messageDevice.setProxy(true);
        messageDevice.setSensorConsistent(true);
        message.setDevice(messageDevice);

        Map<String, Object> signals = assembler.assemble(apply(), message, product(new BigDecimal("10000")));

        assertAll(
            () -> assertEquals(true, signals.get(FraudSignalCodes.DEVICE_ENVIRONMENT_RISK_FLAG)),
            () -> assertEquals(true, signals.get(FraudSignalCodes.DEVICE_ROOTED_FLAG)),
            () -> assertEquals(false, signals.get(FraudSignalCodes.DEVICE_EMULATOR_FLAG)),
            () -> assertEquals(true, signals.get(FraudSignalCodes.DEVICE_PROXY_FLAG)),
            () -> assertEquals(true, signals.get(FraudSignalCodes.DEVICE_TAMPERED_FLAG)),
            () -> assertEquals(false, signals.get(FraudSignalCodes.DEVICE_HOOK_FLAG)),
            () -> assertEquals(false, signals.get(FraudSignalCodes.DEVICE_SENSOR_CONSISTENT_FLAG))
        );
    }

    @Test
    @DisplayName("仅含基础字段的设备不生成伪造的环境风险或阴性信号")
    void shouldNotFabricateEnvironmentSignalsForBasicH5Device() {
        when(deviceMapper.selectByApplyId(1L)).thenReturn(List.of());
        RemoteApplyMessage message = new RemoteApplyMessage();
        DeviceInfo messageDevice = new DeviceInfo();
        messageDevice.setDeviceId("H5-DEVICE-1");
        messageDevice.setCaptureSource("H5");
        message.setDevice(messageDevice);

        Map<String, Object> signals = assembler.assemble(apply(), message, product(new BigDecimal("10000")));

        assertAll(
            () -> assertFalse(signals.containsKey(FraudSignalCodes.DEVICE_ENVIRONMENT_RISK_FLAG)),
            () -> assertFalse(signals.containsKey(FraudSignalCodes.DEVICE_ROOTED_FLAG)),
            () -> assertFalse(signals.containsKey(FraudSignalCodes.DEVICE_EMULATOR_FLAG)),
            () -> assertFalse(signals.containsKey(FraudSignalCodes.DEVICE_SENSOR_CONSISTENT_FLAG))
        );
    }

    @Test
    @DisplayName("行为序列按事件时间计算时长、字段修改、复制粘贴与批量提交特征，无事件不生成特征")
    void shouldAssembleBehaviorSequenceSignalsAndSkipWithoutEvents() {
        when(behaviorEventMapper.selectByApplyId(1L)).thenReturn(List.of(
            event("PAGE_ENTER", LocalDateTime.of(2026, 12, 26, 10, 0, 0), "{}"),
            event("FIELD_CHANGE", LocalDateTime.of(2026, 12, 26, 10, 0, 10), "{\"modifyCount\":1}"),
            event("FIELD_CHANGE", LocalDateTime.of(2026, 12, 26, 10, 0, 20), "{\"modifyCount\":2}"),
            event("COPY_PASTE", LocalDateTime.of(2026, 12, 26, 10, 0, 25), "{\"copyCount\":2}"),
            event("BATCH_SUBMIT", LocalDateTime.of(2026, 12, 26, 10, 0, 30), "{}")));

        Map<String, Object> signals = assembler.assemble(apply(), new RemoteApplyMessage(),
            product(new BigDecimal("10000")));

        when(behaviorEventMapper.selectByApplyId(1L)).thenReturn(List.of());
        Map<String, Object> emptySignals = assembler.assemble(apply(), new RemoteApplyMessage(),
            product(new BigDecimal("10000")));

        assertAll(
            () -> assertEquals(30L, signals.get(FraudSignalCodes.APPLICATION_DURATION_SECONDS)),
            () -> assertEquals(3L, signals.get(FraudSignalCodes.FIELD_CHANGE_COUNT)),
            () -> assertEquals(2L, signals.get(FraudSignalCodes.COPY_PASTE_COUNT)),
            () -> assertEquals(true, signals.get(FraudSignalCodes.BATCH_SUBMIT_FLAG)),
            () -> assertFalse(emptySignals.containsKey(FraudSignalCodes.APPLICATION_DURATION_SECONDS)),
            () -> assertFalse(emptySignals.containsKey(FraudSignalCodes.FIELD_CHANGE_COUNT)),
            () -> assertFalse(emptySignals.containsKey(FraudSignalCodes.BATCH_SUBMIT_FLAG))
        );
    }

    @Test
    @DisplayName("新客首借、额度占比与短期近期逾期信号由客户事实计算")
    void shouldAssembleCustomerAndOverdueSignals() {
        when(applyMapper.countByCustomerExcludingApply(2L, 1L)).thenReturn(0L);
        when(loanContractMapper.countByCustomerId(2L)).thenReturn(1L);
        when(repayScheduleMapper.countOverdueSince(eq(2L), any(LocalDateTime.class), any(LocalDateTime.class)))
            .thenReturn(1L, 0L);
        CreditApply apply = apply();
        apply.setApplyAmount(new BigDecimal("9800"));

        Map<String, Object> signals = assembler.assemble(apply, new RemoteApplyMessage(),
            product(new BigDecimal("10000")));

        assertAll(
            () -> assertEquals(true, signals.get(FraudSignalCodes.NEW_CUSTOMER_FLAG)),
            () -> assertEquals(false, signals.get(FraudSignalCodes.FIRST_LOAN_FLAG)),
            () -> assertEquals(0, new BigDecimal("0.98").compareTo(
                (BigDecimal) signals.get(FraudSignalCodes.APPLY_TO_LIMIT_RATIO))),
            () -> assertEquals(1L, signals.get(FraudSignalCodes.SHORT_TERM_OVERDUE_COUNT_90D)),
            () -> assertEquals(0L, signals.get(FraudSignalCodes.RECENT_OVERDUE_COUNT_30D))
        );
    }

    @Test
    @DisplayName("反欺诈入口信号接入授信固定快照且保留既有准入变量")
    void shouldPopulateFraudSignalsIntoCreditSnapshot() {
        CreditProductMapper productMapper = mock(CreditProductMapper.class);
        CreditProduct product = product(new BigDecimal("10000"));
        product.setProductType("INSTALLMENT");
        product.setInterestRate(new BigDecimal("0.120000"));
        when(productMapper.selectById(3L)).thenReturn(product);
        when(customerMapper.selectLatestByCustomerId(2L)).thenReturn(new CreditCustomer());
        when(applyMapper.countByCustomerExcludingApply(2L, 1L)).thenReturn(0L);
        when(loanContractMapper.countByCustomerId(2L)).thenReturn(0L);
        CreditCustomerDevice device = new CreditCustomerDevice();
        device.setRooted("N");
        device.setEmulator("Y");
        device.setProxyFlag("N");
        device.setSensorConsistent("Y");
        device.setDeviceRiskSummary("{\"riskLevel\":\"HIGH\",\"highRisk\":true,\"emulator\":true}");
        when(deviceMapper.selectByApplyId(1L)).thenReturn(List.of(device));
        when(behaviorEventMapper.selectByApplyId(1L)).thenReturn(List.of(
            event("PAGE_ENTER", LocalDateTime.of(2026, 12, 26, 10, 0, 0), "{}"),
            event("COPY_PASTE", LocalDateTime.of(2026, 12, 26, 10, 0, 20), "{\"copyCount\":1}")));
        RiskDecisionRequestFactory factory = new RiskDecisionRequestFactory(
            mock(CreditContractMapper.class), mock(CreditLineMapper.class), productMapper, applyMapper);
        factory.customerMapper = customerMapper;
        factory.fraudSignalAssembler = assembler;
        CreditApply apply = apply();
        apply.setApplyAmount(new BigDecimal("5000"));

        RemoteRiskDecisionBo request = factory.creditSnapshot(apply, new RemoteApplyMessage());
        Map<String, Object> snapshot = request.getContextSnapshot();

        assertAll(
            () -> assertEquals("INSTALLMENT", snapshot.get("productType")),
            () -> assertEquals(true, snapshot.get(FraudSignalCodes.DEVICE_ENVIRONMENT_RISK_FLAG)),
            () -> assertEquals(true, snapshot.get(FraudSignalCodes.DEVICE_EMULATOR_FLAG)),
            () -> assertEquals(20L, snapshot.get(FraudSignalCodes.APPLICATION_DURATION_SECONDS)),
            () -> assertEquals(1L, snapshot.get(FraudSignalCodes.COPY_PASTE_COUNT)),
            () -> assertEquals(true, snapshot.get(FraudSignalCodes.NEW_CUSTOMER_FLAG)),
            () -> assertEquals(true, snapshot.get(FraudSignalCodes.FIRST_LOAN_FLAG)),
            () -> assertEquals(0, new BigDecimal("0.50").compareTo(
                (BigDecimal) snapshot.get(FraudSignalCodes.APPLY_TO_LIMIT_RATIO)))
        );
    }

    private CreditApply apply() {
        CreditApply apply = new CreditApply();
        apply.setApplyId(1L);
        apply.setApplyNo("CA-FRAUD-1");
        apply.setCustomerId(2L);
        apply.setProductId(3L);
        apply.setApplyAmount(new BigDecimal("5000"));
        apply.setApplyTerm(12);
        apply.setApplyChannel("APP");
        apply.setBuroScore(780);
        apply.setCreateTime(LocalDateTime.of(2026, 12, 26, 10, 0));
        return apply;
    }

    private CreditProduct product(BigDecimal maxAmount) {
        CreditProduct product = new CreditProduct();
        product.setProductId(3L);
        product.setProductType("CASH");
        product.setInterestRate(new BigDecimal("0.100000"));
        product.setMaxAmount(maxAmount);
        return product;
    }

    private RemoteIdentityVerificationVo verification(String type, String status, BigDecimal score,
                                                      String provider, String thresholdVersion,
                                                      List<RemoteIdentityOcrFieldVo> ocrFields) {
        RemoteIdentityVerificationVo vo = new RemoteIdentityVerificationVo();
        vo.setVerificationType(type);
        vo.setStatus(status);
        vo.setScore(score);
        vo.setProvider(provider);
        vo.setThresholdVersion(thresholdVersion);
        vo.setValidFlag("Y");
        vo.setOcrFields(ocrFields);
        return vo;
    }

    private RemoteIdentityOcrFieldVo ocrField(String name, String value) {
        RemoteIdentityOcrFieldVo field = new RemoteIdentityOcrFieldVo();
        field.setFieldName(name);
        field.setFieldValue(value);
        return field;
    }

    private CreditBehaviorEvent event(String type, LocalDateTime eventTime, String attributesJson) {
        CreditBehaviorEvent event = new CreditBehaviorEvent();
        event.setEventType(type);
        event.setEventTime(eventTime);
        event.setAttributesJson(attributesJson);
        event.setApplyId(1L);
        return event;
    }
}

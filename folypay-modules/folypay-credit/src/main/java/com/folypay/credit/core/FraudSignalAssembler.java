package com.folypay.credit.core;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.api.domain.RemoteIdentityOcrFieldVo;
import com.folypay.credit.api.domain.RemoteIdentityVerificationVo;
import com.folypay.credit.api.domain.apply.DeviceInfo;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditBehaviorEvent;
import com.folypay.credit.domain.CreditCustomer;
import com.folypay.credit.domain.CreditCustomerDevice;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.CustomerInfo;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditBehaviorEventMapper;
import com.folypay.credit.mapper.CreditCustomerDeviceMapper;
import com.folypay.credit.mapper.CreditCustomerMapper;
import com.folypay.credit.mapper.CustomerInfoMapper;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.mapper.RepayScheduleMapper;
import com.folypay.credit.service.IIdentityVerificationService;
import com.folypay.risk.api.domain.FraudSignalCodes;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 反欺诈入口信号装配器：从授信进件、身份核验、设备指纹、行为事件与还款历史生成固定快照信号。
 *
 * <p>只输出标志、聚合数量、分数与字段编码，不写入证件号、手机号、姓名等明文敏感信息；
 * 采集缺失或未授权时不伪造默认值，由风险侧按缺失路径转人工。</p>
 */
@Component
@RequiredArgsConstructor
public class FraudSignalAssembler {

    private static final Set<String> BIOMETRIC_TYPES = Set.of("FACE_MATCH", "LIVENESS");
    private static final String FIELD_SOURCE_OCR = "OCR";
    private static final String FIELD_SOURCE_PROFILE = "CUSTOMER_PROFILE";

    private final CustomerInfoMapper customerInfoMapper;
    private final CreditCustomerMapper customerMapper;
    private final CreditCustomerDeviceMapper deviceMapper;
    private final CreditBehaviorEventMapper behaviorEventMapper;
    private final CreditApplyMapper applyMapper;
    private final LoanContractMapper loanContractMapper;
    private final RepayScheduleMapper repayScheduleMapper;
    private final JsonMapper jsonMapper;

    @Lazy
    @Autowired(required = false)
    IIdentityVerificationService identityVerificationService;

    /**
     * 装配本次进件的反欺诈信号；无法从现有数据可靠得到的信号不输出，不伪造默认通过。
     */
    public Map<String, Object> assemble(CreditApply apply, RemoteApplyMessage message, CreditProduct product) {
        Map<String, Object> signals = new LinkedHashMap<>();
        if (apply == null) {
            return signals;
        }
        populateKycSignals(signals, apply, message);
        populateDeviceSignals(signals, apply, message);
        populateBehaviorSignals(signals, apply);
        populateCustomerSignals(signals, apply, product);
        populateOverdueSignals(signals, apply);
        return signals;
    }

    private void populateKycSignals(Map<String, Object> signals, CreditApply apply, RemoteApplyMessage message) {
        signals.put(FraudSignalCodes.IDENTITY_HISTORY_FRAUD_COUNT, 0L);
        if (apply.getApplyId() == null || identityVerificationService == null) {
            return;
        }
        List<RemoteIdentityVerificationVo> history;
        try {
            history = identityVerificationService.listHistory(apply.getMallOrderNo(), apply.getApplyNo(),
                apply.getCustomerId());
        } catch (RuntimeException exception) {
            return;
        }
        if (history == null || history.isEmpty()) {
            return;
        }
        List<RemoteIdentityVerificationVo> valid = history.stream()
            .filter(item -> item != null && !"N".equalsIgnoreCase(item.getValidFlag()))
            .toList();
        if (valid.isEmpty()) {
            return;
        }
        boolean biometricFailed = false;
        boolean biometricBoundary = false;
        BigDecimal faceScore = null;
        BigDecimal livenessScore = null;
        String provider = null;
        String thresholdVersion = null;
        List<RemoteIdentityOcrFieldVo> ocrFields = new ArrayList<>();
        for (RemoteIdentityVerificationVo record : valid) {
            if (StringUtils.isNotBlank(record.getProvider())) {
                provider = record.getProvider().trim();
            }
            if (StringUtils.isNotBlank(record.getThresholdVersion())) {
                thresholdVersion = record.getThresholdVersion().trim();
            }
            if (record.getOcrFields() != null && !record.getOcrFields().isEmpty()) {
                ocrFields = record.getOcrFields();
            }
            if (!BIOMETRIC_TYPES.contains(normalizeType(record.getVerificationType()))) {
                continue;
            }
            String status = normalizeType(record.getStatus());
            if ("REJECT".equals(status)) {
                biometricFailed = true;
            }
            if ("PENDING_REVIEW".equals(status)) {
                biometricBoundary = true;
            }
            if ("FACE_MATCH".equals(normalizeType(record.getVerificationType())) && record.getScore() != null) {
                faceScore = record.getScore();
            }
            if ("LIVENESS".equals(normalizeType(record.getVerificationType())) && record.getScore() != null) {
                livenessScore = record.getScore();
            }
        }
        signals.put(FraudSignalCodes.FACE_VERIFICATION_FAILED, biometricFailed);
        signals.put(FraudSignalCodes.FACE_VERIFICATION_BOUNDARY, biometricBoundary);
        if (faceScore != null) {
            signals.put(FraudSignalCodes.FACE_MATCH_SCORE, faceScore);
        }
        if (livenessScore != null) {
            signals.put(FraudSignalCodes.LIVENESS_SCORE, livenessScore);
        }
        if (provider != null) {
            signals.put(FraudSignalCodes.KYC_PROVIDER, provider);
        }
        if (thresholdVersion != null) {
            signals.put(FraudSignalCodes.KYC_THRESHOLD_VERSION, thresholdVersion);
        }
        populateIdentityMismatch(signals, apply, message, ocrFields);
    }

    private void populateIdentityMismatch(Map<String, Object> signals, CreditApply apply, RemoteApplyMessage message,
                                          List<RemoteIdentityOcrFieldVo> ocrFields) {
        if (ocrFields == null || ocrFields.isEmpty()) {
            return;
        }
        Map<String, String> profile = profileIdentity(apply, message);
        if (profile.isEmpty()) {
            return;
        }
        Set<String> mismatched = new LinkedHashSet<>();
        boolean compared = false;
        for (RemoteIdentityOcrFieldVo field : ocrFields) {
            if (field == null || StringUtils.isBlank(field.getFieldName())
                || StringUtils.isBlank(field.getFieldValue())) {
                continue;
            }
            String profileKey = profileKey(field.getFieldName());
            if (profileKey == null) {
                continue;
            }
            String expected = profile.get(profileKey);
            if (StringUtils.isBlank(expected)) {
                continue;
            }
            compared = true;
            if (!normalizeValue(expected).equals(normalizeValue(field.getFieldValue()))) {
                mismatched.add(mismatchCode(profileKey));
            }
        }
        if (!compared) {
            return;
        }
        signals.put(FraudSignalCodes.IDENTITY_MISMATCH_FLAG, !mismatched.isEmpty());
        signals.put(FraudSignalCodes.IDENTITY_MISMATCH_FIELDS,
            mismatched.isEmpty() ? "NONE" : String.join(",", mismatched));
        signals.put(FraudSignalCodes.IDENTITY_MISMATCH_SOURCES, FIELD_SOURCE_OCR + "," + FIELD_SOURCE_PROFILE);
    }

    private Map<String, String> profileIdentity(CreditApply apply, RemoteApplyMessage message) {
        Map<String, String> profile = new LinkedHashMap<>();
        if (message != null && message.getCustomerInfo() != null) {
            profile.put("customerName", message.getCustomerInfo().getCustomerName());
            profile.put("documentNumber", message.getCustomerInfo().getDocumentNumber());
            profile.put("curp", message.getCustomerInfo().getCurp());
            profile.put("rfc", message.getCustomerInfo().getRfc());
            profile.put("ine", message.getCustomerInfo().getIne());
            profile.put("mobile", message.getCustomerInfo().getMobile());
        }
        if (apply.getCustomerId() != null) {
            if (customerInfoMapper != null) {
                CustomerInfo customerInfo = customerInfoMapper.selectById(apply.getCustomerId());
                if (customerInfo != null) {
                    fillIfBlank(profile, "customerName", customerInfo.getCustomerName());
                    fillIfBlank(profile, "documentNumber", customerInfo.getDocumentNumber());
                    fillIfBlank(profile, "curp", customerInfo.getCurp());
                    fillIfBlank(profile, "rfc", customerInfo.getRfc());
                    fillIfBlank(profile, "ine", customerInfo.getIne());
                    fillIfBlank(profile, "mobile", customerInfo.getMobile());
                }
            }
            if (customerMapper != null) {
                CreditCustomer customer = customerMapper.selectLatestByCustomerId(apply.getCustomerId());
                if (customer != null) {
                    fillIfBlank(profile, "customerName", customer.getCustomerName());
                    fillIfBlank(profile, "curp", customer.getCurp());
                    fillIfBlank(profile, "rfc", customer.getRfc());
                    fillIfBlank(profile, "ine", customer.getIne());
                    fillIfBlank(profile, "mobile", customer.getMobile());
                }
            }
        }
        Map<String, String> normalized = new LinkedHashMap<>();
        profile.forEach((key, value) -> {
            if (StringUtils.isNotBlank(value)) {
                normalized.put(key, value);
            }
        });
        return normalized;
    }

    private void fillIfBlank(Map<String, String> profile, String key, String value) {
        if (StringUtils.isBlank(profile.get(key)) && StringUtils.isNotBlank(value)) {
            profile.put(key, value);
        }
    }

    private String profileKey(String fieldName) {
        String normalized = fieldName.trim().toLowerCase(Locale.ROOT).replace("_", "").replace("-", "");
        return switch (normalized) {
            case "name", "customername", "fullname" -> "customerName";
            case "documentnumber", "documentno", "document", "number", "idnumber" -> "documentNumber";
            case "curp" -> "curp";
            case "rfc" -> "rfc";
            case "ine" -> "ine";
            case "mobile", "phone", "phonenumber" -> "mobile";
            default -> null;
        };
    }

    private String mismatchCode(String profileKey) {
        return switch (profileKey) {
            case "customerName" -> "NAME";
            case "documentNumber" -> "DOCUMENT";
            case "curp" -> "CURP";
            case "rfc" -> "RFC";
            case "ine" -> "INE";
            case "mobile" -> "PHONE";
            default -> profileKey.toUpperCase(Locale.ROOT);
        };
    }

    private String normalizeValue(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    private void populateDeviceSignals(Map<String, Object> signals, CreditApply apply, RemoteApplyMessage message) {
        CreditCustomerDevice device = null;
        if (apply.getApplyId() != null && deviceMapper != null) {
            List<CreditCustomerDevice> devices = deviceMapper.selectByApplyId(apply.getApplyId());
            if (devices != null && !devices.isEmpty()) {
                device = devices.get(devices.size() - 1);
            }
        }
        DeviceInfo messageDevice = message == null ? null : message.getDevice();
        Map<String, Object> summary = device == null ? Map.of() : parseMap(device.getDeviceRiskSummary());
        if (device == null && messageDevice == null) {
            return;
        }
        Boolean rooted = anyTrue(
            device == null ? null : flagValue(device.getRooted()),
            booleanValue(summary.get("rooted")),
            messageDevice == null ? null : messageDevice.getRooted());
        Boolean emulator = anyTrue(
            device == null ? null : flagValue(device.getEmulator()),
            booleanValue(summary.get("emulator")),
            messageDevice == null ? null : messageDevice.getEmulator());
        Boolean proxy = anyTrue(
            device == null ? null : flagValue(device.getProxyFlag()),
            booleanValue(summary.get("proxy")),
            messageDevice == null ? null : messageDevice.getProxy());
        Boolean tampered = anyTrue(
            booleanValue(summary.get("tampered")),
            messageDevice == null ? null : messageDevice.getTampered());
        Boolean hook = anyTrue(
            booleanValue(summary.get("hook")),
            messageDevice == null ? null : messageDevice.getHook());
        Boolean sensorConsistent = anyFalse(
            device == null ? null : flagValue(device.getSensorConsistent()),
            booleanValue(summary.get("sensorConsistent")),
            messageDevice == null ? null : messageDevice.getSensorConsistent());
        boolean summaryHighRisk = Boolean.TRUE.equals(booleanValue(summary.get("highRisk")))
            || isHighRiskLevel(summary.get("riskLevel"));
        boolean environmentRisk = Boolean.TRUE.equals(rooted) || Boolean.TRUE.equals(emulator)
            || Boolean.TRUE.equals(proxy) || Boolean.TRUE.equals(tampered) || Boolean.TRUE.equals(hook)
            || Boolean.FALSE.equals(sensorConsistent) || summaryHighRisk;
        boolean hasEnvironmentSignal = rooted != null || emulator != null || proxy != null
            || tampered != null || hook != null || sensorConsistent != null || summaryHighRisk;
        if (hasEnvironmentSignal) {
            signals.put(FraudSignalCodes.DEVICE_ENVIRONMENT_RISK_FLAG, environmentRisk);
        }
        putBooleanIfPresent(signals, FraudSignalCodes.DEVICE_ROOTED_FLAG, rooted);
        putBooleanIfPresent(signals, FraudSignalCodes.DEVICE_EMULATOR_FLAG, emulator);
        putBooleanIfPresent(signals, FraudSignalCodes.DEVICE_PROXY_FLAG, proxy);
        putBooleanIfPresent(signals, FraudSignalCodes.DEVICE_TAMPERED_FLAG, tampered);
        putBooleanIfPresent(signals, FraudSignalCodes.DEVICE_HOOK_FLAG, hook);
        putBooleanIfPresent(signals, FraudSignalCodes.DEVICE_SENSOR_CONSISTENT_FLAG, sensorConsistent);
    }

    private void putBooleanIfPresent(Map<String, Object> signals, String key, Boolean value) {
        if (value != null) {
            signals.put(key, value);
        }
    }

    private boolean isHighRiskLevel(Object riskLevel) {
        if (riskLevel == null) {
            return false;
        }
        String level = riskLevel.toString().trim().toUpperCase(Locale.ROOT);
        return "HIGH".equals(level) || "CRITICAL".equals(level);
    }

    private void populateBehaviorSignals(Map<String, Object> signals, CreditApply apply) {
        if (apply.getApplyId() == null || behaviorEventMapper == null) {
            return;
        }
        List<CreditBehaviorEvent> events = behaviorEventMapper.selectByApplyId(apply.getApplyId());
        if (events == null || events.isEmpty()) {
            return;
        }
        List<CreditBehaviorEvent> valid = events.stream().filter(item -> item != null).toList();
        if (valid.isEmpty()) {
            return;
        }
        LocalDateTime earliest = null;
        LocalDateTime latest = null;
        long fieldChanges = 0;
        long copyPastes = 0;
        boolean batchSubmit = false;
        Long attributeDurationMs = null;
        for (CreditBehaviorEvent event : valid) {
            LocalDateTime eventTime = event.getEventTime() != null ? event.getEventTime() : event.getClientTime();
            if (eventTime != null) {
                if (earliest == null || eventTime.isBefore(earliest)) {
                    earliest = eventTime;
                }
                if (latest == null || eventTime.isAfter(latest)) {
                    latest = eventTime;
                }
            }
            String type = normalizeType(event.getEventType());
            Map<String, Object> attributes = parseMap(event.getAttributesJson());
            if ("FIELD_CHANGE".equals(type)) {
                fieldChanges += Math.max(1L, longValue(attributes.get("modifyCount"), 1L));
            }
            if ("COPY_PASTE".equals(type)) {
                copyPastes += Math.max(1L, longValue(attributes.get("copyCount"), 1L));
            } else if (attributes.get("copyCount") instanceof Number copyCount && copyCount.longValue() > 0) {
                copyPastes += copyCount.longValue();
            }
            if ("BATCH_SUBMIT".equals(type)) {
                batchSubmit = true;
            }
            Long durationMs = longNullable(attributes.get("durationMs"));
            if (durationMs != null && (attributeDurationMs == null || durationMs > attributeDurationMs)) {
                attributeDurationMs = durationMs;
            }
        }
        long durationSeconds = 0L;
        if (earliest != null && latest != null) {
            durationSeconds = Math.max(0L, Duration.between(earliest, latest).getSeconds());
        }
        if (durationSeconds == 0L && attributeDurationMs != null) {
            durationSeconds = Math.max(0L, attributeDurationMs / 1000L);
        }
        if (earliest != null && latest != null || attributeDurationMs != null) {
            signals.put(FraudSignalCodes.APPLICATION_DURATION_SECONDS, durationSeconds);
        }
        signals.put(FraudSignalCodes.FIELD_CHANGE_COUNT, fieldChanges);
        signals.put(FraudSignalCodes.COPY_PASTE_COUNT, copyPastes);
        signals.put(FraudSignalCodes.BATCH_SUBMIT_FLAG, batchSubmit);
    }

    private void populateCustomerSignals(Map<String, Object> signals, CreditApply apply, CreditProduct product) {
        Long customerId = apply.getCustomerId();
        if (customerId != null && applyMapper != null && apply.getApplyId() != null) {
            long previousApplies = applyMapper.countByCustomerExcludingApply(customerId, apply.getApplyId());
            signals.put(FraudSignalCodes.NEW_CUSTOMER_FLAG, previousApplies == 0L);
        }
        if (customerId != null && loanContractMapper != null) {
            long contracts = loanContractMapper.countByCustomerId(customerId);
            signals.put(FraudSignalCodes.FIRST_LOAN_FLAG, contracts == 0L);
        }
        if (product != null && product.getMaxAmount() != null
            && product.getMaxAmount().compareTo(BigDecimal.ZERO) > 0 && apply.getApplyAmount() != null) {
            signals.put(FraudSignalCodes.APPLY_TO_LIMIT_RATIO,
                apply.getApplyAmount().divide(product.getMaxAmount(), 6, RoundingMode.HALF_UP));
        }
    }

    private void populateOverdueSignals(Map<String, Object> signals, CreditApply apply) {
        Long customerId = apply.getCustomerId();
        if (customerId == null || repayScheduleMapper == null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        signals.put(FraudSignalCodes.SHORT_TERM_OVERDUE_COUNT_90D,
            repayScheduleMapper.countOverdueSince(customerId, now.minusDays(90), now));
        signals.put(FraudSignalCodes.RECENT_OVERDUE_COUNT_30D,
            repayScheduleMapper.countOverdueSince(customerId, now.minusDays(30), now));
    }

    private Map<String, Object> parseMap(String json) {
        if (StringUtils.isBlank(json)) {
            return Map.of();
        }
        try {
            Map<String, Object> parsed = jsonMapper.readValue(json, new TypeReference<>() {
            });
            return parsed == null ? Map.of() : parsed;
        } catch (RuntimeException exception) {
            return Map.of();
        }
    }

    private Boolean flagValue(String value) {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        if ("Y".equals(normalized) || "1".equals(normalized) || "TRUE".equals(normalized)) {
            return Boolean.TRUE;
        }
        if ("N".equals(normalized) || "0".equals(normalized) || "FALSE".equals(normalized)) {
            return Boolean.FALSE;
        }
        return null;
    }

    private Boolean booleanValue(Object value) {
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value instanceof String text) {
            return flagValue(text);
        }
        return null;
    }

    private Boolean anyTrue(Boolean... values) {
        Boolean result = null;
        for (Boolean value : values) {
            if (value == null) {
                continue;
            }
            result = result == null ? value : result || value;
        }
        return result;
    }

    private Boolean anyFalse(Boolean... values) {
        Boolean result = null;
        for (Boolean value : values) {
            if (value == null) {
                continue;
            }
            result = result == null ? value : result && value;
        }
        return result;
    }

    private long longValue(Object value, long defaultValue) {
        Long parsed = longNullable(value);
        return parsed == null ? defaultValue : parsed;
    }

    private Long longNullable(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String text && StringUtils.isNotBlank(text)) {
            try {
                return Long.parseLong(text.trim());
            } catch (NumberFormatException exception) {
                return null;
            }
        }
        return null;
    }

    private String normalizeType(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }
}

package com.folypay.risk.core.datasource;

import com.folypay.risk.config.properties.RiskExternalDataProperties;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * 外部设备指纹查询适配器。
 */
@Component
public class DeviceFingerprintQueryAdapter extends AbstractExternalDataQueryAdapter {

    public static final String CODE = "DEVICE_FINGERPRINT_QUERY";

    @Autowired
    public DeviceFingerprintQueryAdapter(JsonMapper jsonMapper) {
        super(jsonMapper, null, aliasMap(
            "device_id", "deviceId", "deviceId", "deviceId",
            "device_risk_score", "riskScore", "deviceScore", "riskScore",
            "device_emulator", "emulator", "device_rooted", "rooted",
            "device_hooked", "hooked", "device_proxy", "proxy"));
    }

    public DeviceFingerprintQueryAdapter(JsonMapper jsonMapper,
                                         Function<RiskExternalDataProperties.Provider, DataSourceClient> clientFactory) {
        super(jsonMapper, clientFactory, aliasMap(
            "device_id", "deviceId", "deviceId", "deviceId",
            "device_risk_score", "riskScore", "deviceScore", "riskScore",
            "device_emulator", "emulator", "device_rooted", "rooted",
            "device_hooked", "hooked", "device_proxy", "proxy"));
    }

    @Override
    public String dataSourceCode() {
        return CODE;
    }

    @Override
    public Set<String> aliases() {
        return Set.of("DEVICE_FINGERPRINT");
    }

    @Override
    public String providerCode() {
        return CODE + "_PROVIDER";
    }

    @Override
    public Set<String> defaultRequiredScopes() {
        return Set.of("DEVICE_FINGERPRINT");
    }

    @Override
    protected Map<String, FieldType> requiredFields() {
        return Map.of("deviceId", FieldType.STRING);
    }

    @Override
    protected Map<String, FieldType> optionalFields() {
        return Map.of("riskScore", FieldType.NUMBER, "emulator", FieldType.BOOLEAN,
            "rooted", FieldType.BOOLEAN, "hooked", FieldType.BOOLEAN, "proxy", FieldType.BOOLEAN,
            "sensorConsistent", FieldType.BOOLEAN, "collectVersion", FieldType.STRING);
    }

    @Override
    protected String relativePath() {
        return "/device-fingerprint/query";
    }

    @Override
    protected Map<String, Object> mockResponse() {
        return Map.of("deviceId", "MOCK-DEVICE-ID", "riskScore", 8, "emulator", false,
            "rooted", false, "hooked", false, "proxy", false, "sensorConsistent", true,
            "collectVersion", "mock-v1");
    }
}

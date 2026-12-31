package com.folypay.risk.core.datasource;

import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.core.variable.OfflineVariableRepository;
import com.folypay.risk.core.variable.OfflineVariableResolver;
import com.folypay.risk.core.variable.FeatureWindowCalculator;
import com.folypay.risk.core.variable.ResolvedVariable;
import com.folypay.risk.core.variable.VariableDefinition;
import com.folypay.risk.core.variable.VariableResolutionContext;
import com.folypay.risk.core.variable.VariableSnapshot;
import com.folypay.risk.domain.RiskFeatureValue;
import com.folypay.risk.enums.MissingReason;
import com.folypay.risk.enums.VariableSource;
import com.folypay.risk.mapper.RiskFeatureValueMapper;
import com.folypay.risk.mapper.RiskFeatureFactMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("生产离线变量仓库时点读取")
class FeatureValueOfflineVariableRepositoryTest {

    private static final Instant DECISION_TIME = Instant.parse("2026-12-20T10:00:00Z");

    @Test
    @DisplayName("按决策时点与固定离线数据版本读取客户哈希快照并保留时点")
    void shouldReadCustomerSnapshotAsOfDecisionTime() {
        RiskFeatureValueMapper mapper = mock(RiskFeatureValueMapper.class);
        FeatureValueOfflineVariableRepository repository = new FeatureValueOfflineVariableRepository(mapper);
        LocalDateTime observation = LocalDateTime.of(2026, 12, 19, 0, 0);
        RiskFeatureValue stored = value("recent_apply_count_30d", "V1", "CUSTOMER",
            EncryptUtils.encryptBySha256("1001"), "NUMBER", "OFF-V1", observation, observation.plusHours(6));
        stored.setValueNumber(new BigDecimal("4.0000000000"));
        when(mapper.selectPointInTime("recent_apply_count_30d", "V1", "CUSTOMER",
            EncryptUtils.encryptBySha256("1001"), "OFF-V1", LocalDateTime.ofInstant(DECISION_TIME, ZoneOffset.UTC)))
            .thenReturn(stored);

        VariableSnapshot snapshot = repository.findAsOf("recent_apply_count_30d", "V1", "1001", "OFF-V1",
            DECISION_TIME);

        assertAll(
            () -> assertEquals(0, new BigDecimal("4").compareTo((BigDecimal) snapshot.value())),
            () -> assertEquals(MissingReason.NONE, snapshot.missingReason()),
            () -> assertEquals(observation.toInstant(ZoneOffset.UTC), snapshot.eventTime()),
            () -> assertEquals(observation.plusHours(6).toInstant(ZoneOffset.UTC), snapshot.availableTime())
        );
        verify(mapper).selectPointInTime("recent_apply_count_30d", "V1", "CUSTOMER",
            EncryptUtils.encryptBySha256("1001"), "OFF-V1", LocalDateTime.ofInstant(DECISION_TIME, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("支持带主体类型键并正确映射布尔、字符串、JSON与缺失原因")
    void shouldMapTypesPrefixSubjectAndMissingReasons() {
        RiskFeatureValueMapper mapper = mock(RiskFeatureValueMapper.class);
        FeatureValueOfflineVariableRepository repository = new FeatureValueOfflineVariableRepository(mapper);
        LocalDateTime time = LocalDateTime.of(2026, 12, 19, 0, 0);
        RiskFeatureValue boolValue = value("device_emulator", "V2", "DEVICE", "dev-hash", "BOOLEAN",
            "OFF-V1", time, time);
        boolValue.setValueBool("Y");
        when(mapper.selectPointInTime("device_emulator", "V2", "DEVICE", "dev-hash", "OFF-V1",
            LocalDateTime.ofInstant(DECISION_TIME, ZoneOffset.UTC))).thenReturn(boolValue);
        VariableSnapshot bool = repository.findAsOf("device_emulator", "V2", "DEVICE:dev-hash", "OFF-V1",
            DECISION_TIME);
        assertEquals(Boolean.TRUE, bool.value());

        RiskFeatureValue missing = value("bureau_score", "V1", "CUSTOMER", "h", "NUMBER", "OFF-V1", time, time);
        missing.setQualityStatus("MISSING");
        missing.setMissingReason("TIMEOUT");
        when(mapper.selectPointInTime(anyString(), anyString(), anyString(), anyString(), anyString(), any()))
            .thenReturn(missing);
        VariableSnapshot missingSnapshot = repository.findAsOf("bureau_score", "V1", "1001", "OFF-V1", DECISION_TIME);
        assertAll(
            () -> assertEquals(MissingReason.TIMEOUT, missingSnapshot.missingReason()),
            () -> assertEquals(time.toInstant(ZoneOffset.UTC), missingSnapshot.eventTime())
        );

        RiskFeatureValue text = value("device_id", "V1", "DEVICE", "dev-hash", "STRING", "OFF-V1", time, time);
        text.setValueString("device-raw-hash");
        when(mapper.selectPointInTime(anyString(), anyString(), anyString(), anyString(), anyString(), any()))
            .thenReturn(text);
        assertEquals("device-raw-hash", repository.findAsOf("device_id", "V1", "DEVICE:dev-hash", "OFF-V1",
            DECISION_TIME).value());

        when(mapper.selectPointInTime(anyString(), anyString(), anyString(), anyString(), anyString(), any()))
            .thenReturn(null);
        assertEquals(MissingReason.NOT_COLLECTED,
            repository.findAsOf("missing", "V1", "1001", "OFF-V1", DECISION_TIME).missingReason());
        assertThrows(RuntimeException.class,
            () -> repository.findAsOf("missing", "V1", "CAMERA:cam-hash", "OFF-V1", DECISION_TIME));
    }

    @Test
    @DisplayName("离线解析器向仓库传入冻结决策时点并兼容旧固定接口")
    void shouldPassFrozenDecisionTimeToRepository() {
        AtomicReference<Instant> capturedAsOf = new AtomicReference<>();
        OfflineVariableRepository pointInTimeRepo = new OfflineVariableRepository() {
            @Override
            public VariableSnapshot find(String variableCode, String calculationVersion, String subjectKey,
                                         String dataVersion) {
                throw new IllegalStateException("应使用带时点的读取方法");
            }

            @Override
            public VariableSnapshot findAsOf(String variableCode, String calculationVersion, String subjectKey,
                                             String dataVersion, Instant asOf) {
                capturedAsOf.set(asOf);
                return VariableSnapshot.present(new BigDecimal("9"), DECISION_TIME.minusSeconds(1), DECISION_TIME);
            }
        };
        OfflineVariableResolver resolver = new OfflineVariableResolver(pointInTimeRepo);
        ResolvedVariable resolved = resolver.resolve(
            VariableDefinition.basic("recent_apply_count_30d", "NUMBER", VariableSource.OFFLINE,
                "risk_feature_value", "V1"),
            new VariableResolutionContext(DECISION_TIME, "1001", "OFF-V1", Map.of()), Map.of());
        AtomicReference<Instant> legacyAsOf = new AtomicReference<>();
        OfflineVariableRepository legacyRepo = (code, version, subject, dataVersion) ->
            VariableSnapshot.present("legacy", DECISION_TIME.minusSeconds(1), DECISION_TIME);
        ResolvedVariable legacy = new OfflineVariableResolver(legacyRepo).resolve(
            VariableDefinition.basic("legacy_text", "STRING", VariableSource.OFFLINE,
                "risk_feature_value", "V1"),
            new VariableResolutionContext(DECISION_TIME, "1001", "OFF-V1", Map.of()), Map.of());

        assertAll(
            () -> assertEquals(DECISION_TIME, capturedAsOf.get()),
            () -> assertEquals(0, new BigDecimal("9").compareTo((BigDecimal) resolved.value())),
            () -> assertEquals("legacy", legacy.value()),
            () -> assertTrue(legacyAsOf.get() == null)
        );
    }

    @Test
    @DisplayName("新客无历史快照与事实时窗口申请次数和金额明确计算为零")
    void shouldCalculateZeroForThinFileWindowCounters() {
        RiskFeatureValueMapper storedMapper = mock(RiskFeatureValueMapper.class);
        RiskFeatureFactMapper factMapper = mock(RiskFeatureFactMapper.class);
        when(storedMapper.selectPointInTime(anyString(), anyString(), anyString(), anyString(), anyString(), any()))
            .thenReturn(null);
        when(factMapper.selectWindow(anyString(), anyString(), anyString(), any(), any()))
            .thenReturn(List.of());
        FeatureValueOfflineVariableRepository repository = new FeatureValueOfflineVariableRepository(
            storedMapper, null, null, factMapper, new FeatureWindowCalculator());

        VariableSnapshot count = repository.findAsOf("recent_apply_count_30d", "V1", "1001", "OFF-V1",
            DECISION_TIME);
        VariableSnapshot amount = repository.findAsOf("recent_apply_amount_30d", "V1", "1001", "OFF-V1",
            DECISION_TIME);

        assertAll(
            () -> assertEquals(MissingReason.NONE, count.missingReason()),
            () -> assertEquals(MissingReason.NONE, amount.missingReason()),
            () -> assertEquals(0, BigDecimal.ZERO.compareTo((BigDecimal) count.value())),
            () -> assertEquals(0, BigDecimal.ZERO.compareTo((BigDecimal) amount.value()))
        );
    }

    private RiskFeatureValue value(String code, String version, String subjectType, String subjectHash,
                                   String dataType, String offlineVersion, LocalDateTime observation,
                                   LocalDateTime available) {
        RiskFeatureValue value = new RiskFeatureValue();
        value.setVariableCode(code);
        value.setVariableVersion(version);
        value.setSubjectType(subjectType);
        value.setSubjectHash(subjectHash);
        value.setDataType(dataType);
        value.setObservationTime(observation);
        value.setAvailableTime(available);
        value.setOfflineDataVersion(offlineVersion);
        value.setQualityStatus("NORMAL");
        value.setMissingReason("NONE");
        value.setDelFlag("0");
        return value;
    }
}

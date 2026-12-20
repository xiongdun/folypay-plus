package com.folypay.mall.integration.foal;

import com.folypay.mall.integration.foal.client.FoalClient;
import com.folypay.mall.integration.foal.client.FoalClientException;
import com.folypay.mall.integration.foal.client.FoalModels;
import com.folypay.mall.integration.foal.config.FoalIntegrationProperties;
import com.folypay.mall.integration.foal.domain.FoalExternalMapping;
import com.folypay.mall.integration.foal.domain.FoalSyncCheckpoint;
import com.folypay.mall.integration.foal.mapper.FoalExternalMappingMapper;
import com.folypay.mall.integration.foal.mapper.FoalSyncCheckpointMapper;
import com.folypay.mall.integration.foal.service.FoalMasterDataSyncService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class FoalMasterDataSyncServiceTest {

    private final FoalClient client = mock(FoalClient.class);
    private final FoalExternalMappingMapper mappingMapper = mock(FoalExternalMappingMapper.class);
    private final FoalSyncCheckpointMapper checkpointMapper = mock(FoalSyncCheckpointMapper.class);
    private final AtomicReference<FoalSyncCheckpoint> checkpoint = new AtomicReference<>();
    private final List<FoalExternalMapping> mappings = new ArrayList<>();
    private FoalMasterDataSyncService service;
    private Instant from;
    private Instant to;

    @BeforeEach
    void setUp() {
        FoalIntegrationProperties properties = FoalTestSupport.properties();
        Clock clock = Clock.fixed(Instant.parse("2026-12-19T06:00:00Z"), ZoneOffset.UTC);
        service = new FoalMasterDataSyncService(client, mappingMapper, checkpointMapper, properties, clock);
        from = Instant.parse("2026-12-18T00:00:00Z");
        to = Instant.parse("2026-12-19T00:00:00Z");
        when(checkpointMapper.selectOne(any())).thenAnswer(invocation -> checkpoint.get());
        when(checkpointMapper.insert(any(FoalSyncCheckpoint.class))).thenAnswer(invocation -> {
            FoalSyncCheckpoint value = invocation.getArgument(0);
            value.setCheckpointId(1L);
            checkpoint.set(value);
            return 1;
        });
        when(checkpointMapper.updateById(any(FoalSyncCheckpoint.class))).thenAnswer(invocation -> {
            checkpoint.set(invocation.getArgument(0));
            return 1;
        });
        when(mappingMapper.selectOne(any())).thenReturn(null);
        when(mappingMapper.insert(any(FoalExternalMapping.class))).thenAnswer(invocation -> {
            FoalExternalMapping mapping = invocation.getArgument(0);
            mapping.setMappingId((long) mappings.size() + 1);
            mappings.add(mapping);
            return 1;
        });
    }

    @Test
    void partialPageFailureKeepsConsistentVersionAndResumesCheckpointIdempotently() {
        FoalModels.Page<FoalModels.MasterData> page1 = new FoalModels.Page<>(List.of(
            item("SKU-1"), item("SKU-2")), 1, 2, 3);
        FoalModels.Page<FoalModels.MasterData> page2 = new FoalModels.Page<>(List.of(item("SKU-3")),
            2, 2, 3);
        when(client.masterData(eq("PRODUCT"), eq(1), eq(2), eq(from), eq(to))).thenReturn(page1);
        when(client.masterData(eq("PRODUCT"), eq(2), eq(2), eq(from), eq(to)))
            .thenThrow(new FoalClientException(FoalClientException.Category.TRANSPORT, "synthetic failure"))
            .thenReturn(page2);

        assertThatThrownBy(() -> service.synchronize("PRODUCT", from, to))
            .isInstanceOf(FoalClientException.class);
        assertThat(checkpoint.get().getStatus()).isEqualTo("FAILED");
        assertThat(checkpoint.get().getNextPage()).isEqualTo(2);
        assertThat(checkpoint.get().getConsistentVersion()).isNull();
        assertThat(checkpoint.get().getLastSuccessTime()).isNull();
        assertThat(mappings).hasSize(2);

        FoalModels.SyncSnapshot completed = service.synchronize("PRODUCT", from, to);
        assertThat(completed.consistentVersion()).isEqualTo(checkpoint.get().getSyncVersion());
        assertThat(completed.lastSuccessTime()).isEqualTo(LocalDateTime.ofInstant(
            Instant.parse("2026-12-19T06:00:00Z"), ZoneOffset.UTC));
        assertThat(completed.realtime()).isFalse();
        assertThat(completed.itemCount()).isEqualTo(3);
        assertThat(mappings).hasSize(3);
        verify(client, times(1)).masterData("PRODUCT", 1, 2, from, to);
        verify(client, times(2)).masterData("PRODUCT", 2, 2, from, to);

        FoalModels.SyncSnapshot repeated = service.synchronize("PRODUCT", from, to);
        assertThat(repeated.consistentVersion()).isEqualTo(completed.consistentVersion());
        verifyNoMoreInteractions(client);
        assertThat(service.cachedSnapshot("PRODUCT").realtime()).isFalse();
        assertThat(service.cachedSnapshot("PRODUCT").lastSuccessTime()).isEqualTo(completed.lastSuccessTime());
    }

    @Test
    void failedSnapshotIsNeverPresentedAsRealtimeOrLastSuccess() {
        when(client.masterData(any(), anyInt(), anyInt(), any(), any()))
            .thenThrow(new FoalClientException(FoalClientException.Category.TIMEOUT, "timeout"));
        assertThatThrownBy(() -> service.synchronize("STORE", from, to));
        assertThatThrownBy(() -> service.cachedSnapshot("STORE"))
            .hasMessageContaining("尚无成功同步快照");
    }

    @Test
    void explicitInternalMappingIsStoredButGuessedNamesAreNeverAutoBound() {
        when(client.masterData(eq("PRODUCT"), eq(1), eq(2), eq(from), eq(to)))
            .thenReturn(new FoalModels.Page<>(List.of(
                new FoalModels.MasterData("SKU-1", "{\"skuNo\":\"SKU-1\",\"mallGoodsId\":\"201\"}", null),
                new FoalModels.MasterData("SKU-2", "{\"skuNo\":\"SKU-2\",\"name\":\"201\"}", null)),
                1, 1, 2));

        service.synchronize("PRODUCT", from, to);

        assertThat(mappings).hasSize(2);
        assertThat(mappings.get(0).getInternalId()).isEqualTo("201");
        assertThat(mappings.get(1).getInternalId()).isNull();
    }

    private static FoalModels.MasterData item(String id) {
        return new FoalModels.MasterData(id, "{\"skuNo\":\"" + id + "\"}", "2026-12-18T10:00:00Z");
    }
}

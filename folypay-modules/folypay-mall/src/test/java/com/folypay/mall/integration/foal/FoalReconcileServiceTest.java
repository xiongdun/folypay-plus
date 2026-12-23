package com.folypay.mall.integration.foal;

import com.folypay.mall.integration.foal.client.FoalClient;
import com.folypay.mall.integration.foal.client.FoalModels;
import com.folypay.mall.integration.foal.config.FoalIntegrationProperties;
import com.folypay.mall.integration.foal.domain.FoalChannelRequest;
import com.folypay.mall.integration.foal.domain.FoalExternalMapping;
import com.folypay.mall.integration.foal.domain.FoalReconcileDifference;
import com.folypay.mall.integration.foal.mapper.FoalChannelRequestMapper;
import com.folypay.mall.integration.foal.mapper.FoalExternalMappingMapper;
import com.folypay.mall.integration.foal.mapper.FoalReconcileDifferenceMapper;
import com.folypay.mall.integration.foal.service.FoalChannelRequestStore;
import com.folypay.mall.integration.foal.service.FoalDeliveryFactHandler;
import com.folypay.mall.integration.foal.service.FoalReconcileService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

class FoalReconcileServiceTest {

    private static final LocalDate BUSINESS_DATE = LocalDate.of(2026, 12, 18);
    private final FoalClient client = mock(FoalClient.class);
    private final FoalExternalMappingMapper mappingMapper = mock(FoalExternalMappingMapper.class);
    private final FoalChannelRequestMapper requestMapper = mock(FoalChannelRequestMapper.class);
    private final FoalChannelRequestStore requestStore = mock(FoalChannelRequestStore.class);
    private final FoalReconcileDifferenceMapper differenceMapper = mock(FoalReconcileDifferenceMapper.class);
    private final FoalDeliveryFactHandler handler = mock(FoalDeliveryFactHandler.class);
    private final List<FoalReconcileDifference> differences = new ArrayList<>();
    private FoalReconcileService service;
    private FoalChannelRequest delivery;

    @BeforeEach
    void setUp() {
        FoalIntegrationProperties properties = FoalTestSupport.properties();
        service = new FoalReconcileService(client, mappingMapper, requestMapper, requestStore,
            differenceMapper, handler, properties, FoalTestSupport.jsonMapper());
        FoalExternalMapping mapping = new FoalExternalMapping();
        mapping.setMappingType("ORDER");
        mapping.setExternalId("FOAL-ORDER-1");
        mapping.setInternalId("MALL-ORDER-1");
        mapping.setOwnerSystem("NEW");
        when(mappingMapper.selectOne(any())).thenReturn(mapping);
        when(mappingMapper.selectCount(any())).thenReturn(0L);
        when(requestMapper.selectCount(any())).thenReturn(0L);
        delivery = new FoalChannelRequest();
        delivery.setRequestPk(1L);
        delivery.setOperation("DELIVERY");
        delivery.setRequestId("DELIVERY-1");
        delivery.setInternalOrderNo("MALL-ORDER-1");
        delivery.setExternalOrderNo("FOAL-ORDER-1");
        delivery.setStatus("PENDING");
        when(requestMapper.selectOne(any())).thenReturn(delivery);
        when(differenceMapper.selectOne(any())).thenAnswer(invocation -> differences.stream()
            .filter(difference -> "AUTO_RECOVERED".equals(difference.getStatus())).findFirst().orElse(null));
        when(differenceMapper.insert(any(FoalReconcileDifference.class))).thenAnswer(invocation -> {
            FoalReconcileDifference difference = invocation.getArgument(0);
            difference.setDifferenceId((long) differences.size() + 1);
            differences.add(difference);
            return 1;
        });
        when(differenceMapper.updateById(any(FoalReconcileDifference.class))).thenReturn(1);
        when(differenceMapper.selectCount(any())).thenAnswer(invocation -> (long) differences.size());
        when(differenceMapper.selectById(any())).thenAnswer(invocation -> differences.getFirst());
        when(client.dailyStatistics(any(), any())).thenReturn(new FoalModels.Statistics(0, 0, 0));
    }

    @Test
    void verifiedExternalDeliveryRecoversOnlyOriginalRequestAndRepeatIsIdempotent() {
        when(client.orders(anyInt(), anyInt(), any(), any())).thenReturn(new FoalModels.Page<>(
            List.of(FoalTestSupport.externalOrder("DELIVERY-1", 40)), 1, 1, 1));
        service.reconcile(BUSINESS_DATE);
        FoalReconcileDifference recovery = differences.stream()
            .filter(difference -> "DELIVERY_RECOVERY".equals(difference.getDifferenceType())).findFirst().orElseThrow();
        assertThat(recovery.getStatus()).isEqualTo("AUTO_RECOVERED");
        assertThat(recovery.getRecoveryRequestId()).isEqualTo("DELIVERY-1");
        verify(handler).confirmExternalDelivery(eq("MALL-ORDER-1"), eq("DELIVERY-1"), startsWith("RECONCILE:"),
            eq("1M8GDM9AXKP042788"));
        verify(requestStore).complete(1L, "FOAL-ORDER-1", "CUSTOMER-1", 40, 0, true);

        service.reconcile(BUSINESS_DATE);
        verify(handler, times(1)).confirmExternalDelivery(any(), any(), any(), any());
        verify(requestStore, times(1)).complete(anyLong(), any(), any(), any(), anyLong(), anyBoolean());
    }

    @Test
    void missingRequestIdOrInvalidTransitionStaysManualWithoutCreditSideEffect() {
        when(client.orders(anyInt(), anyInt(), any(), any())).thenReturn(new FoalModels.Page<>(
            List.of(FoalTestSupport.externalOrder("DIFFERENT-REQUEST", 40)), 1, 1, 1));
        service.reconcile(BUSINESS_DATE);
        assertThat(differences).anySatisfy(difference -> {
            assertThat(difference.getDifferenceType()).isEqualTo("DELIVERY_MISSING");
            assertThat(difference.getStatus()).isEqualTo("MANUAL_REQUIRED");
        });
        verifyNoInteractions(handler);
        verifyNoInteractions(requestStore);
    }

    @Test
    void statisticsDifferenceAndManualResolutionNeverModifyTransactions() {
        when(client.orders(anyInt(), anyInt(), any(), any())).thenReturn(new FoalModels.Page<>(List.of(), 1, 1, 0));
        when(client.dailyStatistics(any(), any())).thenReturn(new FoalModels.Statistics(9, 8, 7));
        service.reconcile(BUSINESS_DATE);
        assertThat(differences).extracting(FoalReconcileDifference::getDifferenceType)
            .contains("PRODUCT_COUNT", "STATISTICS_ORDERS", "STATISTICS_DELIVERIES");
        verifyNoInteractions(handler);
        verifyNoInteractions(requestStore);

        FoalReconcileDifference first = differences.getFirst();
        service.resolveManually(first.getDifferenceId(), "synthetic-operator", "reviewed evidence only");
        assertThat(first.getStatus()).isEqualTo("MANUAL_RESOLVED");
        verifyNoInteractions(handler);
        verifyNoInteractions(requestStore);
    }
}

package com.folypay.mall.store;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.store.domain.StoreEvidence;
import com.folypay.mall.store.mapper.StoreEvidenceMapper;
import com.folypay.mall.store.service.StoreAccessService;
import com.folypay.mall.store.service.StoreAuditService;
import com.folypay.mall.store.service.StoreEvidenceService;
import com.folypay.mall.store.service.StoreOrderService;
import com.folypay.mall.store.service.StoreSession;
import com.folypay.mall.store.service.StoreWorkbenchModels;
import com.folypay.mall.store.service.StoreWorkbenchProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StoreEvidenceServiceTest {
    private static final String VIN = "1HGCM82633A004352";
    @Mock
    private StoreAccessService accessService;
    @Mock
    private StoreOrderService orderService;
    @Mock
    private StoreEvidenceMapper evidenceMapper;
    @Mock
    private StoreAuditService auditService;
    private StoreEvidenceService service;
    private MallOrder order;

    @BeforeEach
    void setUp() {
        StoreWorkbenchProperties properties = new StoreWorkbenchProperties();
        service = new StoreEvidenceService(accessService, orderService, evidenceMapper, properties, auditService,
            JsonMapper.builder().build());
        order = new MallOrder();
        order.setOrderId(1L);
        order.setOrderNo("MO1");
        order.setStoreId(2L);
        order.setVehicleVin(VIN);
        order.setStatus(OrderStatusEnum.CREDIT_APPROVED.getCode());
        order.setCreditContractNo("CC1");
        order.setDownPayment(BigDecimal.ONE);
        when(accessService.require(any())).thenReturn(new StoreSession(10L, 2L, Set.of("store:*")));
        when(orderService.requireOrder("MO1", 2L)).thenReturn(order);
    }

    @Test
    void blankDraftAndStaleVersionCannotOverwriteServer() {
        StoreWorkbenchModels.EvidenceRequest blank = new StoreWorkbenchModels.EvidenceRequest();
        blank.setExpectedVersion(0);
        assertThrows(ServiceException.class, () -> service.saveEvidence("MO1", blank, false));

        StoreWorkbenchModels.EvidenceRequest stale = new StoreWorkbenchModels.EvidenceRequest();
        stale.setExpectedVersion(3);
        stale.setVin(VIN);
        assertThrows(ServiceException.class, () -> service.saveEvidence("MO1", stale, false));
        verify(evidenceMapper, never()).insert(any(StoreEvidence.class));
    }

    @Test
    void vinMustMatchOrderAndEvidenceVersionsAreAppendOnly() {
        StoreWorkbenchModels.EvidenceRequest wrongVin = request(0);
        wrongVin.setVin("1HGCM82633A004353");
        assertThrows(ServiceException.class, () -> service.saveEvidence("MO1", wrongVin, false));

        StoreWorkbenchModels.EvidenceRequest valid = request(0);
        StoreWorkbenchModels.EvidenceResponse saved = service.saveEvidence("MO1", valid, false);
        assertEquals(1, saved.getVersion());
        assertEquals(VIN, saved.getVin());
        verify(evidenceMapper).insert(argThat((StoreEvidence evidence) -> evidence.getVersion() == 1
            && evidence.getStatus().equals("DRAFT")));
    }

    @Test
    void deliveredEvidenceOnlyAcceptsReasonedCorrectionAndKeepsLockedVersion() {
        StoreEvidence locked = new StoreEvidence();
        locked.setOrderId(1L);
        locked.setVersion(1);
        locked.setStatus("LOCKED");
        locked.setVin(VIN);
        locked.setImagesJson("{\"STAMP\":\"oss://store/evidence/MO1/old.enc\"}");
        when(evidenceMapper.findLatest(1L)).thenReturn(locked);
        StoreWorkbenchModels.EvidenceRequest correction = request(1);
        correction.setCorrectionReason("补充左侧影像");
        correction.setImages(Map.of("LEFT", "oss://store/evidence/MO1/left.enc"));
        StoreWorkbenchModels.EvidenceResponse result = service.saveEvidence("MO1", correction, true);
        assertEquals(2, result.getVersion());
        assertEquals("CORRECTION", result.getStatus());
        assertEquals("LOCKED", locked.getStatus());
        verify(evidenceMapper, never()).updateById(locked);
    }

    @Test
    void precheckReturnsUnifiedCreditAndEvidenceBlockersWithoutToken() {
        order.setStatus(OrderStatusEnum.PENDING_CREDIT.getCode());
        StoreWorkbenchModels.PrecheckResponse result = service.precheck("MO1");
        assertFalse(result.isCanDeliver());
        assertTrue(result.getBlockers().contains("ORDER_NOT_CREDIT_APPROVED"));
        assertTrue(result.getMissingItems().contains("EVIDENCE_DRAFT"));
        assertNull(result.getConfirmationToken());
    }

    private StoreWorkbenchModels.EvidenceRequest request(int version) {
        StoreWorkbenchModels.EvidenceRequest request = new StoreWorkbenchModels.EvidenceRequest();
        request.setExpectedVersion(version);
        request.setVin(VIN);
        request.setEmergencyContactName("Contact");
        request.setEmergencyContactPhone("5550000000");
        request.setAuthorizationConfirmed(true);
        request.setImages(Map.of("STAMP", "oss://store/evidence/MO1/stamp.enc"));
        return request;
    }
}

package com.folypay.mall.store;

import cn.hutool.crypto.digest.DigestUtil;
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
import java.util.List;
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
    @Mock
    private com.folypay.mall.purchase.mapper.MallCollectionOrderMapper collectionOrderMapper;
    private StoreEvidenceService service;
    private MallOrder order;

    @BeforeEach
    void setUp() {
        StoreWorkbenchProperties properties = new StoreWorkbenchProperties();
        service = new StoreEvidenceService(accessService, orderService, evidenceMapper, properties, auditService,
            JsonMapper.builder().build(), List.of(), collectionOrderMapper);
        order = new MallOrder();
        order.setOrderId(1L);
        order.setOrderNo("MO1");
        order.setStoreId(2L);
        order.setVehicleVin(VIN);
        order.setStatus(OrderStatusEnum.CREDIT_APPROVED.getCode());
        order.setCreditContractNo("CC1");
        order.setDownPayment(BigDecimal.ONE);
        lenient().when(accessService.require(any())).thenReturn(new StoreSession(10L, 2L, Set.of("store:*")));
        lenient().when(orderService.requireOrder("MO1", 2L)).thenReturn(order);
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
        locked.setImagesJson("{\"STAMP\":\"oss://store/evidence/MO1/STAMP/0123456789abcdef0123456789abcdef.enc\"}");
        when(evidenceMapper.findLatest(1L)).thenReturn(locked);
        StoreWorkbenchModels.EvidenceRequest correction = request(1);
        correction.setCorrectionReason("补充左侧影像");
        correction.setImages(Map.of("LEFT", "oss://store/evidence/MO1/LEFT/0123456789abcdef0123456789abcdef.enc"));
        StoreWorkbenchModels.EvidenceResponse result = service.saveEvidence("MO1", correction, true);
        assertEquals(2, result.getVersion());
        assertEquals("CORRECTION", result.getStatus());
        assertEquals("LOCKED", locked.getStatus());
        verify(evidenceMapper, never()).updateById(locked);
    }

    @Test
    void customerVehicleEvidenceAppendsDraftPreservingExistingFieldsAndReportsMissingPhotos() {
        StoreEvidence existing = new StoreEvidence();
        existing.setOrderId(1L);
        existing.setVersion(1);
        existing.setStatus("DRAFT");
        existing.setVin(VIN);
        existing.setImagesJson("{\"STAMP\":\"oss://store/evidence/MO1/STAMP/0123456789abcdef0123456789abcdef.enc\"}");
        when(evidenceMapper.findLatest(1L)).thenReturn(existing);
        StoreWorkbenchModels.VehicleEvidenceRequest request = new StoreWorkbenchModels.VehicleEvidenceRequest();
        request.setExpectedVersion(1);
        request.setImages(Map.of("FRONT", "oss://store/evidence/MO1/FRONT/0123456789abcdef0123456789abcdef.enc"));

        StoreWorkbenchModels.VehicleEvidenceResponse saved =
            service.saveCustomerVehicleEvidence(order, request);

        assertEquals(2, saved.getVersion());
        assertTrue(saved.getImages().containsKey("STAMP"));
        assertTrue(saved.getImages().containsKey("FRONT"));
        assertFalse(saved.getMissingItems().contains("FRONT"));
        assertTrue(saved.getMissingItems().containsAll(List.of("REAR", "LEFT", "RIGHT")));
        verify(evidenceMapper).insert(argThat((StoreEvidence evidence) -> evidence.getVersion() == 2
            && "DRAFT".equals(evidence.getStatus()) && VIN.equals(evidence.getVin())));
    }

    @Test
    void customerVehicleEvidenceRejectsBlankDraftToProtectSavedImages() {
        StoreWorkbenchModels.VehicleEvidenceRequest blank = new StoreWorkbenchModels.VehicleEvidenceRequest();
        blank.setExpectedVersion(0);
        blank.setImages(Map.of());

        assertThrows(ServiceException.class, () -> service.saveCustomerVehicleEvidence(order, blank));
        verify(evidenceMapper, never()).insert(any(StoreEvidence.class));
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

    @Test
    void precheckBlocksMissingContractAndUnconfirmedDownPayment() {
        order.setStatus(OrderStatusEnum.CREDIT_APPROVED.getCode());
        order.setCreditContractNo(null);
        order.setDownPayment(BigDecimal.ZERO);
        StoreWorkbenchModels.PrecheckResponse result = service.precheck("MO1");
        assertFalse(result.isCanDeliver());
        assertTrue(result.getBlockers().contains("CREDIT_CONTRACT_NOT_SIGNED"));
        assertTrue(result.getBlockers().contains("DOWN_PAYMENT_NOT_CONFIRMED"));
        assertNull(result.getConfirmationToken());
    }

    @Test
    void completeEvidenceMintsSingleVersionBoundConfirmationAndPassesHardGate() {
        StoreEvidence evidence = new StoreEvidence();
        evidence.setEvidenceId(9L);
        evidence.setOrderId(1L);
        evidence.setVersion(2);
        evidence.setStatus("DRAFT");
        evidence.setVin(VIN);
        evidence.setEmergencyContactName("Contact");
        evidence.setEmergencyContactPhone("5550000000");
        evidence.setAuthorizationConfirmed(true);
        evidence.setImagesJson("{\"VIN\":\"oss://store/evidence/MO1/VIN/0123456789abcdef0123456789abcdef.enc\","
            + "\"STAMP\":\"oss://store/evidence/MO1/STAMP/0123456789abcdef0123456789abcdef.enc\","
            + "\"FRONT\":\"oss://store/evidence/MO1/FRONT/0123456789abcdef0123456789abcdef.enc\","
            + "\"REAR\":\"oss://store/evidence/MO1/REAR/0123456789abcdef0123456789abcdef.enc\","
            + "\"LEFT\":\"oss://store/evidence/MO1/LEFT/0123456789abcdef0123456789abcdef.enc\","
            + "\"RIGHT\":\"oss://store/evidence/MO1/RIGHT/0123456789abcdef0123456789abcdef.enc\"}");
        when(evidenceMapper.findLatest(1L)).thenReturn(evidence);
        StoreWorkbenchModels.PrecheckResponse result = service.precheck("MO1");
        assertTrue(result.isCanDeliver());
        assertEquals(2, result.getEvidenceVersion());
        assertNotNull(result.getConfirmationToken());
        assertEquals(DigestUtil.sha256Hex(result.getConfirmationToken()), evidence.getConfirmationTokenHash());
        assertDoesNotThrow(() -> service.assertDeliverable(order, evidence));
        evidence.setImagesJson("{\"STAMP\":\"oss://store/evidence/MO1/STAMP/0123456789abcdef0123456789abcdef.enc\"}");
        assertThrows(ServiceException.class, () -> service.assertDeliverable(order, evidence));
    }

    @Test
    void assistedEvidenceAllowsMissingVinAndEmergencyContactAndFullPaymentPrecheckPasses() {
        order.setSource("STORE_ASSISTED");
        order.setPayType("FULL");
        order.setStatus(OrderStatusEnum.UNPAID.getCode());
        order.setVehicleVin(null);
        order.setCreditContractNo(null);
        order.setDownPayment(BigDecimal.ZERO);
        StoreWorkbenchModels.EvidenceRequest draft = new StoreWorkbenchModels.EvidenceRequest();
        draft.setExpectedVersion(0);
        draft.setEmergencyContactRelationship("Hermano");
        draft.setImages(Map.of("STAMP", "oss://store/evidence/MO1/STAMP/0123456789abcdef0123456789abcdef.enc"));

        StoreWorkbenchModels.EvidenceResponse saved = service.saveEvidence("MO1", draft, false);

        assertEquals(1, saved.getVersion());
        assertNull(saved.getVin());
        assertEquals("Hermano", saved.getEmergencyContactRelationship());
        StoreEvidence evidence = new StoreEvidence();
        evidence.setEvidenceId(9L);
        evidence.setOrderId(1L);
        evidence.setVersion(1);
        evidence.setStatus("DRAFT");
        evidence.setVin(VIN);
        evidence.setAuthorizationConfirmed(false);
        evidence.setImagesJson("{\"STAMP\":\"oss://store/evidence/MO1/STAMP/0123456789abcdef0123456789abcdef.enc\","
            + "\"FRONT\":\"oss://store/evidence/MO1/FRONT/0123456789abcdef0123456789abcdef.enc\","
            + "\"REAR\":\"oss://store/evidence/MO1/REAR/0123456789abcdef0123456789abcdef.enc\","
            + "\"LEFT\":\"oss://store/evidence/MO1/LEFT/0123456789abcdef0123456789abcdef.enc\","
            + "\"RIGHT\":\"oss://store/evidence/MO1/RIGHT/0123456789abcdef0123456789abcdef.enc\"}");
        when(evidenceMapper.findLatest(1L)).thenReturn(evidence);

        when(collectionOrderMapper.selectCount(any())).thenReturn(0L);
        StoreWorkbenchModels.PrecheckResponse blocked = service.precheck("MO1");
        assertFalse(blocked.isCanDeliver());
        assertTrue(blocked.getMissingItems().isEmpty());
        assertTrue(blocked.getBlockers().contains("FULL_PAYMENT_NOT_CONFIRMED"));
        assertNull(blocked.getConfirmationToken());
        assertThrows(ServiceException.class, () -> service.assertDeliverable(order, evidence));

        when(collectionOrderMapper.selectCount(any())).thenReturn(1L);
        StoreWorkbenchModels.PrecheckResponse precheck = service.precheck("MO1");

        assertTrue(precheck.isCanDeliver());
        assertTrue(precheck.getMissingItems().isEmpty());
        assertTrue(precheck.getBlockers().isEmpty());
        assertNotNull(precheck.getConfirmationToken());
        assertDoesNotThrow(() -> service.assertDeliverable(order, evidence));
    }

    @Test
    void assistedPrecheckReportsVINPlaceholderBeforePickupAndRequiredImagesOnly() {
        order.setSource("STORE_ASSISTED");
        order.setPayType("FULL");
        order.setStatus(OrderStatusEnum.UNPAID.getCode());
        order.setVehicleVin(null);
        order.setCreditContractNo(null);
        order.setDownPayment(BigDecimal.ZERO);
        StoreEvidence evidence = new StoreEvidence();
        evidence.setEvidenceId(9L);
        evidence.setOrderId(1L);
        evidence.setVersion(1);
        evidence.setStatus("DRAFT");
        evidence.setImagesJson("{\"STAMP\":\"oss://store/evidence/MO1/STAMP/0123456789abcdef0123456789abcdef.enc\"}");
        when(evidenceMapper.findLatest(1L)).thenReturn(evidence);

        StoreWorkbenchModels.PrecheckResponse precheck = service.precheck("MO1");

        assertFalse(precheck.isCanDeliver());
        assertTrue(precheck.getMissingItems().contains("VIN"));
        assertFalse(precheck.getMissingItems().contains("VIN_MISMATCH"));
        assertTrue(precheck.getMissingItems().containsAll(List.of("FRONT", "REAR", "LEFT", "RIGHT")));
        assertFalse(precheck.getMissingItems().contains("STAMP"));
        assertFalse(precheck.getMissingItems().contains("VIN_IMAGE"));
        assertTrue(precheck.getBlockers().contains("FULL_PAYMENT_NOT_CONFIRMED"));
        assertFalse(precheck.getBlockers().contains("ORDER_NOT_CREDIT_APPROVED"));
    }

    private StoreWorkbenchModels.EvidenceRequest request(int version) {
        StoreWorkbenchModels.EvidenceRequest request = new StoreWorkbenchModels.EvidenceRequest();
        request.setExpectedVersion(version);
        request.setVin(VIN);
        request.setEmergencyContactName("Contact");
        request.setEmergencyContactPhone("5550000000");
        request.setAuthorizationConfirmed(true);
        request.setImages(Map.of("STAMP", "oss://store/evidence/MO1/STAMP/0123456789abcdef0123456789abcdef.enc"));
        return request;
    }
}

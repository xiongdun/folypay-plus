package com.folypay.mall.evidence;

import com.folypay.credit.api.domain.RemoteOrderEvidenceAssetVo;
import com.folypay.mall.credit.MallCreditService;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.enums.PayTypeEnum;
import com.folypay.mall.evidence.domain.vo.OrderEvidenceAssetVo;
import com.folypay.mall.evidence.domain.vo.OrderEvidenceCatalogVo;
import com.folypay.mall.evidence.service.OrderEvidenceAccessAuditService;
import com.folypay.mall.evidence.service.OrderEvidencePreviewClient;
import com.folypay.mall.evidence.service.OrderEvidenceService;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.store.domain.StoreEvidence;
import com.folypay.mall.store.mapper.StoreEvidenceMapper;
import com.folypay.mall.store.service.StoreAccessService;
import com.folypay.mall.store.service.StoreOrderService;
import com.folypay.mall.store.service.StoreSession;
import com.folypay.common.core.exception.ServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrderEvidenceServiceTest {
    private static final String ORDER_NO = "MSED7F7583FA10E22673AC0C8F";
    private static final Long ORDER_ID = 2138082040413769730L;
    private static final Long STORE_ID = 910000000000006509L;
    private static final Long EMPLOYEE_ID = 2137748996356079618L;
    private static final String IDENTITY_REF = "oss://credit/identity/2138082498131341314/" + ORDER_NO + "/front.enc";
    private static final String BACK_REF = "oss://credit/identity/2138082498131341314/" + ORDER_NO + "/back.enc";
    private static final String SIGN_REF = "oss://credit/contract/2136713434365530114/" + ORDER_NO + "/sign.enc";
    private static final String STAMP_REF = "oss://store/evidence/" + ORDER_NO + "/STAMP/a.enc";
    private static final String FRONT_REF = "oss://store/evidence/" + ORDER_NO + "/FRONT/b.enc";

    private StoreAccessService accessService;
    private StoreOrderService storeOrderService;
    private StoreEvidenceMapper evidenceMapper;
    private MallOrderMapper orderMapper;
    private MallCreditService mallCreditService;
    private OrderEvidencePreviewClient previewClient;
    private OrderEvidenceAccessAuditService auditService;
    private TestableService service;
    private MallOrder order;

    @BeforeEach
    void setUp() {
        accessService = mock(StoreAccessService.class);
        storeOrderService = mock(StoreOrderService.class);
        evidenceMapper = mock(StoreEvidenceMapper.class);
        orderMapper = mock(MallOrderMapper.class);
        mallCreditService = mock(MallCreditService.class);
        previewClient = mock(OrderEvidencePreviewClient.class);
        auditService = mock(OrderEvidenceAccessAuditService.class);
        order = new MallOrder();
        order.setOrderId(ORDER_ID);
        order.setOrderNo(ORDER_NO);
        order.setStoreId(STORE_ID);
        order.setPayType(PayTypeEnum.INSTALLMENT.getCode());
        service = new TestableService(accessService, storeOrderService, evidenceMapper, orderMapper,
            mallCreditService, previewClient, auditService, new JsonMapper());
        when(previewClient.createPreviewUrl(eq(ORDER_NO), anyString()))
            .thenAnswer(invocation -> "/resource/order-evidence/files/content?key=" + invocation.getArgument(1));
    }

    @Test
    void storeCatalogGroupsCreditAndVehicleAssetsAndAuditsSuccess() {
        when(accessService.require("store:evidence:list"))
            .thenReturn(new StoreSession(EMPLOYEE_ID, STORE_ID, Set.of("store:evidence:list")));
        when(storeOrderService.requireOrder(ORDER_NO, STORE_ID)).thenReturn(order);
        when(mallCreditService.getOrderEvidenceAssets(ORDER_NO)).thenReturn(List.of(
            credit("IDENTITY_DOCUMENT", "INE_FRONT", "AVAILABLE", null, IDENTITY_REF),
            credit("IDENTITY_DOCUMENT", "INE_BACK", "AVAILABLE", null, BACK_REF),
            credit("LIVENESS", "LIVENESS", "UNAVAILABLE", "MOCK_PLACEHOLDER", null),
            credit("LIVENESS", "FACE_MATCH", "UNAVAILABLE", "MOCK_PLACEHOLDER", null),
            credit("SIGNATURE", "SIGNATURE", "AVAILABLE", null, SIGN_REF)));
        StoreEvidence evidence = new StoreEvidence();
        evidence.setImagesJson("{\"STAMP\":\"" + STAMP_REF + "\",\"FRONT\":\"" + FRONT_REF + "\"}");
        when(evidenceMapper.findLatest(ORDER_ID)).thenReturn(evidence);

        OrderEvidenceCatalogVo catalog = service.storeCatalog(ORDER_NO);

        assertEquals(ORDER_NO, catalog.getOrderNo());
        assertEquals(List.of("IDENTITY_DOCUMENT", "LIVENESS", "SIGNATURE", "VEHICLE"),
            catalog.getCategories().stream().map(item -> item.getCategory()).toList());
        Map<String, OrderEvidenceAssetVo> items = byCode(catalog);
        assertEquals(11, items.size());
        assertTrue(items.get("INE_FRONT").getPreviewUrl().startsWith("/resource/order-evidence/files/content?key="));
        assertNotNull(items.get("INE_BACK").getPreviewUrl());
        assertEquals("UNAVAILABLE", items.get("LIVENESS").getState());
        assertEquals("MOCK_PLACEHOLDER", items.get("LIVENESS").getUnavailableReason());
        assertNull(items.get("LIVENESS").getPreviewUrl());
        assertEquals("UNAVAILABLE", items.get("REAR").getState());
        assertEquals("MISSING", items.get("REAR").getUnavailableReason());
        assertNotNull(items.get("STAMP").getPreviewUrl());
        assertNotNull(items.get("FRONT").getPreviewUrl());
        assertNull(items.get("VIN").getPreviewUrl());
        verify(auditService).record("STORE", EMPLOYEE_ID, STORE_ID, ORDER_NO, null, null, "LIST", true, "ok");
        verify(auditService).record("STORE", EMPLOYEE_ID, STORE_ID, ORDER_NO, "VEHICLE", "STAMP", "PREVIEW", true,
            "ok");
        verify(auditService, never()).record(anyString(), any(), any(), anyString(), any(), any(), anyString(),
            eq(false), anyString());
    }

    @Test
    void storeCatalogRejectsOtherStoreOrderAndAuditsDenied() {
        when(accessService.require("store:evidence:list"))
            .thenReturn(new StoreSession(EMPLOYEE_ID, 99L, Set.of("store:evidence:list")));
        when(storeOrderService.requireOrder(ORDER_NO, 99L)).thenThrow(new ServiceException("订单不存在"));

        ServiceException error = assertThrows(ServiceException.class, () -> service.storeCatalog(ORDER_NO));
        assertEquals("订单不存在", error.getMessage());
        verify(mallCreditService, never()).getOrderEvidenceAssets(anyString());
        verify(previewClient, never()).createPreviewUrl(anyString(), anyString());
        verify(auditService).record("STORE", EMPLOYEE_ID, 99L, ORDER_NO, null, null, "LIST", false, "订单不存在");
    }

    @Test
    void adminCatalogRequiresIndependentPermissionAndAuditsDenied() {
        service.adminAllowed = false;
        when(orderMapper.selectById(ORDER_ID)).thenReturn(order);

        ServiceException error = assertThrows(ServiceException.class, () -> service.adminCatalog(ORDER_ID));
        assertEquals("无权限查看订单影像", error.getMessage());
        verify(mallCreditService, never()).getOrderEvidenceAssets(anyString());
        verify(previewClient, never()).createPreviewUrl(anyString(), anyString());
        verify(auditService).record("ADMIN", 88L, STORE_ID, ORDER_NO, null, null, "LIST", false,
            "missing mall:order:evidence:query");
    }

    @Test
    void adminWithPermissionReceivesCatalogAndAudit() {
        service.adminAllowed = true;
        when(orderMapper.selectById(ORDER_ID)).thenReturn(order);
        when(mallCreditService.getOrderEvidenceAssets(ORDER_NO)).thenReturn(List.of(
            credit("IDENTITY_DOCUMENT", "INE_FRONT", "AVAILABLE", null, IDENTITY_REF)));
        when(evidenceMapper.findLatest(ORDER_ID)).thenReturn(null);

        OrderEvidenceCatalogVo catalog = service.adminCatalog(ORDER_ID);
        assertEquals(List.of("IDENTITY_DOCUMENT", "LIVENESS", "SIGNATURE", "VEHICLE"),
            catalog.getCategories().stream().map(item -> item.getCategory()).toList());
        verify(auditService).record("ADMIN", 88L, STORE_ID, ORDER_NO, null, null, "LIST", true, "ok");
    }

    @Test
    void previewFailureMarksAssetUnavailableWithoutFailingCatalog() {
        when(accessService.require("store:evidence:list"))
            .thenReturn(new StoreSession(EMPLOYEE_ID, STORE_ID, Set.of("store:evidence:list")));
        when(storeOrderService.requireOrder(ORDER_NO, STORE_ID)).thenReturn(order);
        when(mallCreditService.getOrderEvidenceAssets(ORDER_NO)).thenReturn(List.of());
        StoreEvidence evidence = new StoreEvidence();
        evidence.setImagesJson("{\"STAMP\":\"" + STAMP_REF + "\"}");
        when(evidenceMapper.findLatest(ORDER_ID)).thenReturn(evidence);
        when(previewClient.createPreviewUrl(ORDER_NO, STAMP_REF)).thenThrow(new ServiceException("解密失败"));

        OrderEvidenceCatalogVo catalog = service.storeCatalog(ORDER_NO);
        OrderEvidenceAssetVo stamp = byCode(catalog).get("STAMP");
        assertEquals("UNAVAILABLE", stamp.getState());
        assertEquals("PREVIEW_FAILED", stamp.getUnavailableReason());
        assertNull(stamp.getPreviewUrl());
        verify(auditService).record("STORE", EMPLOYEE_ID, STORE_ID, ORDER_NO, "VEHICLE", "STAMP", "PREVIEW", false,
            "解密失败");
    }

    @Test
    void nonInstallmentOrderOnlyShowsVehicleCategory() {
        order.setPayType(PayTypeEnum.FULL.getCode());
        when(accessService.require("store:evidence:list"))
            .thenReturn(new StoreSession(EMPLOYEE_ID, STORE_ID, Set.of("store:evidence:list")));
        when(storeOrderService.requireOrder(ORDER_NO, STORE_ID)).thenReturn(order);
        when(evidenceMapper.findLatest(ORDER_ID)).thenReturn(null);

        OrderEvidenceCatalogVo catalog = service.storeCatalog(ORDER_NO);
        assertEquals(List.of("VEHICLE"), catalog.getCategories().stream().map(item -> item.getCategory()).toList());
        assertEquals(6, catalog.getCategories().getFirst().getItems().size());
        verify(mallCreditService, never()).getOrderEvidenceAssets(anyString());
    }

    @Test
    void vehicleReferenceOutsideOrderDirectoryIsUnsupported() {
        when(accessService.require("store:evidence:list"))
            .thenReturn(new StoreSession(EMPLOYEE_ID, STORE_ID, Set.of("store:evidence:list")));
        when(storeOrderService.requireOrder(ORDER_NO, STORE_ID)).thenReturn(order);
        when(mallCreditService.getOrderEvidenceAssets(ORDER_NO)).thenReturn(List.of());
        StoreEvidence evidence = new StoreEvidence();
        evidence.setImagesJson("{\"STAMP\":\"oss://store/evidence/OTHER/STAMP/a.enc\"}");
        when(evidenceMapper.findLatest(ORDER_ID)).thenReturn(evidence);

        OrderEvidenceCatalogVo catalog = service.storeCatalog(ORDER_NO);
        assertEquals("UNSUPPORTED", byCode(catalog).get("STAMP").getUnavailableReason());
        verify(previewClient, never()).createPreviewUrl(anyString(), anyString());
    }

    private static Map<String, OrderEvidenceAssetVo> byCode(OrderEvidenceCatalogVo catalog) {
        return catalog.getCategories().stream().flatMap(category -> category.getItems().stream())
            .collect(Collectors.toMap(OrderEvidenceAssetVo::getCode, item -> item));
    }

    private static RemoteOrderEvidenceAssetVo credit(String category, String code, String state, String reason,
                                                     String ref) {
        RemoteOrderEvidenceAssetVo vo = new RemoteOrderEvidenceAssetVo();
        vo.setCategory(category);
        vo.setCode(code);
        vo.setState(state);
        vo.setUnavailableReason(reason);
        vo.setResourceRef(ref);
        return vo;
    }

    private static class TestableService extends OrderEvidenceService {
        private boolean adminAllowed;

        TestableService(StoreAccessService accessService, StoreOrderService storeOrderService,
                        StoreEvidenceMapper evidenceMapper, MallOrderMapper orderMapper,
                        MallCreditService mallCreditService, OrderEvidencePreviewClient previewClient,
                        OrderEvidenceAccessAuditService auditService, JsonMapper jsonMapper) {
            super(accessService, storeOrderService, evidenceMapper, orderMapper, mallCreditService, previewClient,
                auditService, jsonMapper);
        }

        @Override
        protected Long currentAdminId() {
            return 88L;
        }

        @Override
        protected boolean hasAdminEvidencePermission() {
            return adminAllowed;
        }
    }
}

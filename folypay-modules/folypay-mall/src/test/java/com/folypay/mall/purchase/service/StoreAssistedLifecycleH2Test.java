package com.folypay.mall.purchase.service;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.injector.DefaultSqlInjector;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.SpringUtils;
import com.folypay.credit.api.domain.RemoteCreditActionVo;
import com.folypay.credit.api.domain.RemoteCreditDraftCreateBo;
import com.folypay.credit.api.domain.RemoteCreditGrantStateVo;
import com.folypay.credit.api.domain.RemoteCreditOfferSelectBo;
import com.folypay.credit.api.domain.RemoteCreditVersionVo;
import com.folypay.credit.api.domain.RemoteLoanApplyVo;
import com.folypay.credit.api.domain.apply.ApplyHeader;
import com.folypay.credit.api.domain.apply.ApplyInfo;
import com.folypay.credit.api.domain.apply.CustomerBasicInfo;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.mall.api.domain.store.RemoteStoreEmployeeAuthVo;
import com.folypay.mall.api.domain.store.RemoteStoreEmployeeLoginBo;
import com.folypay.mall.config.properties.MallInstallmentProperties;
import com.folypay.mall.config.properties.MallPurchaseProperties;
import com.folypay.mall.credit.MallCreditService;
import com.folypay.mall.domain.MallGoods;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.MallOrderItem;
import com.folypay.mall.domain.MallStore;
import com.folypay.mall.domain.bo.AppInstallmentSubmitBo;
import com.folypay.mall.dubbo.RemoteMallServiceImpl;
import com.folypay.mall.enums.EnableStatusEnum;
import com.folypay.mall.enums.GoodsStatusEnum;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.enums.PayTypeEnum;
import com.folypay.mall.integration.foal.service.FoalOutboxService;
import com.folypay.mall.mapper.MallGoodsMapper;
import com.folypay.mall.mapper.MallOrderItemMapper;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.mapper.MallStoreMapper;
import com.folypay.mall.purchase.domain.bo.PurchaseCreditConfirmBo;
import com.folypay.mall.purchase.domain.bo.PurchaseCreditSelectBo;
import com.folypay.mall.purchase.domain.bo.PurchaseCreditSignBo;
import com.folypay.mall.purchase.mapper.MallCollectionOrderMapper;
import com.folypay.mall.purchase.mapper.MallOrderDeliveryMapper;
import com.folypay.mall.purchase.mapper.MallPurchaseProcessMapper;
import com.folypay.mall.service.impl.AppOrderServiceImpl;
import com.folypay.mall.service.impl.InstallmentProfileValidator;
import com.folypay.mall.service.impl.MallOrderServiceImpl;
import com.folypay.mall.store.domain.MallOrderClaim;
import com.folypay.mall.store.domain.StoreDeliveryRequest;
import com.folypay.mall.store.domain.StoreEvidence;
import com.folypay.mall.store.domain.StoreOperationAudit;
import com.folypay.mall.store.domain.StoreOrderRequest;
import com.folypay.mall.store.domain.StoreOutbox;
import com.folypay.mall.store.mapper.MallOrderClaimMapper;
import com.folypay.mall.store.mapper.StoreDeliveryRequestMapper;
import com.folypay.mall.store.mapper.StoreEvidenceMapper;
import com.folypay.mall.store.mapper.StoreOperationAuditMapper;
import com.folypay.mall.store.mapper.StoreOrderRequestMapper;
import com.folypay.mall.store.mapper.StoreOutboxMapper;
import com.folypay.mall.store.service.StoreAccessService;
import com.folypay.mall.store.service.StoreAssistedClaimService;
import com.folypay.mall.store.service.StoreAuditService;
import com.folypay.mall.store.service.StoreChannelAdapter;
import com.folypay.mall.store.service.StoreChannelResult;
import com.folypay.mall.store.service.StoreDeliveryService;
import com.folypay.mall.store.service.StoreEvidenceService;
import com.folypay.mall.store.service.StoreOrderService;
import com.folypay.mall.store.service.StorePhoneNormalizer;
import com.folypay.mall.store.service.StorePickupService;
import com.folypay.mall.store.service.StoreSession;
import com.folypay.mall.store.service.StoreWorkbenchModels;
import com.folypay.mall.store.service.StoreWorkbenchProperties;
import com.folypay.system.api.RemoteUserService;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import tools.jackson.databind.json.JsonMapper;

import javax.sql.DataSource;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;
import org.mockito.ArgumentMatchers;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * 真实 H2/MyBatis 事务下跑通代客下单、认领、授权旅程、证据、提车核销与交付用信全链路。
 * 外部信贷与 FOAL 使用可观察桩，验证失败恢复时不重复建授信申请或 FOAL 订单。
 */
class StoreAssistedLifecycleH2Test {
    private static final String URL = "jdbc:h2:mem:store_assisted_lifecycle;MODE=PostgreSQL;"
        + "DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000";
    private static final String VIN = "1HGCM82633A004352";
    private static final String WRONG_VIN = "1HGCM82633A004353";
    private static final String PHONE = "5512345678";
    private static final Long CUSTOMER_ID = 7L;
    private static final Long STORE_ID = 2L;
    private static final Long GOODS_ID = 201L;
    private static final String REQUEST_ID = "REQ-ASSISTED-1";

    private AnnotationConfigApplicationContext context;
    private JdbcTemplate jdbc;
    private StoreOrderService orderService;
    private StoreAssistedClaimService claimService;
    private StoreEvidenceService evidenceService;
    private StoreDeliveryService deliveryService;
    private StorePickupService pickupService;
    private PurchaseCreditJourneyService creditJourney;
    private RemoteMallServiceImpl remoteMallService;
    private MallOrderMapper orderMapper;
    private MallGoodsMapper goodsMapper;
    private MallCreditService mallCreditService;
    private RemoteUserService remoteUserService;
    private FailingFoalAdapter adapter;
    private StoreWorkbenchProperties properties;
    private FoalOutboxService foalOutboxService;

    private final AtomicBoolean draftPersisted = new AtomicBoolean();
    private final AtomicBoolean failDraftCreateOnce = new AtomicBoolean();
    private final AtomicBoolean signed = new AtomicBoolean();
    private final AtomicInteger createDraftCalls = new AtomicInteger();
    private final AtomicInteger saveDraftCalls = new AtomicInteger();
    private final AtomicInteger selectOfferCalls = new AtomicInteger();
    private final AtomicInteger confirmOfferCalls = new AtomicInteger();
    private final AtomicInteger signOfferCalls = new AtomicInteger();
    private final AtomicInteger applyLoanCalls = new AtomicInteger();
    private final List<RemoteCreditDraftCreateBo> draftCreateRequests = new ArrayList<>();
    private final List<RemoteCreditOfferSelectBo> selectRequests = new ArrayList<>();

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigApplicationContext(TestConfig.class);
        jdbc = context.getBean(JdbcTemplate.class);
        resetSchema(jdbc);
        seedCatalog(jdbc);
        orderService = context.getBean(StoreOrderService.class);
        claimService = context.getBean(StoreAssistedClaimService.class);
        evidenceService = context.getBean(StoreEvidenceService.class);
        deliveryService = context.getBean(StoreDeliveryService.class);
        pickupService = context.getBean(StorePickupService.class);
        creditJourney = context.getBean(PurchaseCreditJourneyService.class);
        remoteMallService = context.getBean(RemoteMallServiceImpl.class);
        orderMapper = context.getBean(MallOrderMapper.class);
        goodsMapper = context.getBean(MallGoodsMapper.class);
        mallCreditService = context.getBean(MallCreditService.class);
        remoteUserService = context.getBean(RemoteUserService.class);
        adapter = context.getBean(FailingFoalAdapter.class);
        properties = context.getBean(StoreWorkbenchProperties.class);
        properties.setEmployeeChannel("INTERNAL");
        foalOutboxService = context.getBean(FoalOutboxService.class);
        when(context.getBean(StoreAccessService.class).require(anyString()))
            .thenReturn(new StoreSession(10L, STORE_ID, Set.of("store:*")));
        when(remoteUserService.selectPhonenumberById(CUSTOMER_ID)).thenReturn("+52 55 1234 5678");
        doReturn(CUSTOMER_ID).when(creditJourney).currentUserId();
        stubCreditService();
    }

    @AfterEach
    void tearDown() {
        if (context != null) {
            context.close();
        }
    }

    @Test
    void fullPaymentAssistedOrderLifecycleCompletesWithoutCreditOrFoalSideEffects() {
        try (var login = mockStatic(com.folypay.common.satoken.utils.LoginHelper.class)) {
            login.when(com.folypay.common.satoken.utils.LoginHelper::getUserId).thenReturn(CUSTOMER_ID);
            StoreWorkbenchModels.OrderCreateRequest request = createRequest("REQ-FULL-1", "FULL");
            StoreWorkbenchModels.OrderSummary summary = orderService.createOrder(request);
            assertNotNull(summary.getOrderNo());
            assertEquals("STORE_ASSISTED", summary.getSource());
            assertEquals("FULL", summary.getPayType());
            assertEquals("UNPAID", summary.getStatus());
            assertEquals("OFFLINE", summary.getCollectionSource());
            MallOrder created = loadOrder(summary.getOrderNo());
            assertNull(created.getUserId());
            assertEquals("", created.getContactName());
            assertEquals("+525512345678", created.getContactPhone());
            assertEquals(4, goodsMapper.selectById(GOODS_ID).getStockQuantity());

            claimService.claim(summary.getOrderNo(), "CLAIM-FULL-1");
            MallOrder claimed = loadOrder(summary.getOrderNo());
            assertEquals(CUSTOMER_ID, claimed.getUserId());
            assertEquals("CLAIMED", claimed.getClaimStatus());
            assertEquals(0, adapter.prepareOrderCalls);
            assertEquals(0, adapter.createOrderCalls);

            uploadCustomerRequiredEvidence(summary.getOrderNo());
            com.folypay.mall.purchase.domain.MallCollectionOrder paidCollection =
                new com.folypay.mall.purchase.domain.MallCollectionOrder();
            paidCollection.setCollectionId(9001L);
            paidCollection.setOrderId(claimed.getOrderId());
            paidCollection.setStatus("SUCCESS");
            paidCollection.setSourceType("OFFLINE");
            paidCollection.setPaidAt(java.time.LocalDateTime.now());
            when(context.getBean(MallCollectionOrderMapper.class).selectList(any())).thenReturn(List.of(paidCollection));
            when(context.getBean(MallCollectionOrderMapper.class).selectCount(any())).thenReturn(1L);
            StoreWorkbenchModels.PickupRequest pickup = pickupRequest("PICK-FULL-1", VIN);
            StoreWorkbenchModels.DeliveryResponse response = pickupService.confirmPickup(summary.getOrderNo(), pickup);
            assertEquals("PICK-FULL-1", response.getDeliveryRequestId());
            MallOrder completed = loadOrder(summary.getOrderNo());
            assertEquals("COMPLETED", completed.getStatus());
            assertEquals(VIN, completed.getVehicleVin());
            assertNotNull(completed.getDeliverTime());
            assertEquals(0, createDraftCalls.get());
            assertEquals(0, applyLoanCalls.get());
            assertEquals(0, adapter.prepareDeliveryCalls);
            assertEquals(0, adapter.confirmDeliveryCalls);
            StoreWorkbenchModels.TimelineResponse timeline = orderService.timeline(summary.getOrderNo());
            assertEquals("PICKUP_COMPLETED", timeline.getCurrentStep());
            assertTrue(timeline.getEntries().stream()
                .anyMatch(entry -> "PICKUP_COMPLETED".equals(entry.getCode()) && entry.isReached()));
            assertFalse(timeline.getEntries().stream()
                .anyMatch(entry -> "PROFILE_SUBMITTED".equals(entry.getCode())
                    || "CONTRACT_SIGNED".equals(entry.getCode())));
        }
    }

    @Test
    void pendingAndClaimAcceptCanonicalLocalAndPlusBoundPhonesAndRejectUnboundOrMismatch() {
        try (var login = mockStatic(com.folypay.common.satoken.utils.LoginHelper.class)) {
            login.when(com.folypay.common.satoken.utils.LoginHelper::getUserId).thenReturn(CUSTOMER_ID);
            List<String[]> matchingCases = List.of(
                new String[]{"5512345678", "525512345678"},
                new String[]{"5512345679", "5512345679"},
                new String[]{"5512345680", "+52 5512345680"});
            for (int i = 0; i < matchingCases.size(); i++) {
                when(remoteUserService.selectPhonenumberById(CUSTOMER_ID)).thenReturn(matchingCases.get(i)[1]);
                StoreWorkbenchModels.OrderCreateRequest request = createRequest("REQ-PHONE-" + i, "FULL");
                request.setCustomerPhone(matchingCases.get(i)[0]);
                request.setCustomerPhoneConfirm(matchingCases.get(i)[0]);
                StoreWorkbenchModels.OrderSummary summary = orderService.createOrder(request);
                assertTrue(claimService.pendingForCurrentUser().stream()
                    .anyMatch(item -> summary.getOrderNo().equals(item.getOrderNo())), matchingCases.get(i)[1]);
                assertEquals(summary.getOrderNo(), claimService.claim(summary.getOrderNo(), "CLAIM-PHONE-" + i).getOrderNo());
                assertEquals(CUSTOMER_ID, loadOrder(summary.getOrderNo()).getUserId());
            }

            when(remoteUserService.selectPhonenumberById(CUSTOMER_ID)).thenReturn(null);
            StoreWorkbenchModels.OrderCreateRequest unboundRequest = createRequest("REQ-PHONE-UNBOUND", "FULL");
            unboundRequest.setCustomerPhone("5512345681");
            unboundRequest.setCustomerPhoneConfirm("5512345681");
            StoreWorkbenchModels.OrderSummary unboundOrder = orderService.createOrder(unboundRequest);
            assertTrue(claimService.pendingForCurrentUser().isEmpty());
            ServiceException unbound = assertThrows(ServiceException.class,
                () -> claimService.claim(unboundOrder.getOrderNo(), "CLAIM-PHONE-UNBOUND"));
            assertEquals("订单不存在或无权访问", unbound.getMessage());

            when(remoteUserService.selectPhonenumberById(CUSTOMER_ID)).thenReturn("5599999999");
            assertTrue(claimService.pendingForCurrentUser().isEmpty());
            ServiceException mismatch = assertThrows(ServiceException.class,
                () -> claimService.claim(unboundOrder.getOrderNo(), "CLAIM-PHONE-MISMATCH"));
            assertEquals("订单不存在或无权访问", mismatch.getMessage());
            assertNull(loadOrder(unboundOrder.getOrderNo()).getUserId());
        }
    }

    @Test
    void installmentLifecycleRecoversDraftAndFoalTimeoutsAndCompletesLoanOnce() {
        properties.setEmployeeChannel("FOAL");
        adapter.validVin = VIN;
        adapter.failCreateOnce = true;
        adapter.failConfirmDeliveryOnce = true;
        try (var login = mockStatic(com.folypay.common.satoken.utils.LoginHelper.class)) {
            login.when(com.folypay.common.satoken.utils.LoginHelper::getUserId).thenReturn(CUSTOMER_ID);

            // 1) 门店建单：不建 FOAL 单、不调旧授信、不要求姓名/VIN/首付/期数。
            StoreWorkbenchModels.OrderSummary summary = orderService.createOrder(createRequest(REQUEST_ID, "INSTALLMENT"));
            String orderNo = summary.getOrderNo();
            MallOrder created = loadOrder(orderNo);
            assertEquals("PENDING_CREDIT", created.getStatus());
            assertNull(created.getUserId());
            assertEquals("", created.getContactName());
            assertNull(created.getVehicleVin());
            assertEquals(0, adapter.prepareOrderCalls);
            assertEquals(0, adapter.createOrderCalls);
            assertEquals(1, adapter.validatePrerequisitesCalls);

            // 2) 客户认领：FOAL 请求行与认领同事务准备，提交后建单超时留待原请求恢复。
            assertFalse(claimService.claim(orderNo, "CLAIM-1").isIdempotent());
            assertTrue(claimService.claim(orderNo, "CLAIM-2").isIdempotent());
            assertEquals(1, adapter.prepareOrderCalls);
            assertEquals(1, adapter.createOrderCalls);
            assertTrue(adapter.createdRequests.isEmpty());
            adapter.recoverPendingCreate();
            assertEquals(1, adapter.createdRequests.size());
            assertTrue(adapter.createdRequests.contains(REQUEST_ID));
            assertEquals(2, adapter.createOrderCalls);
            MallOrder claimed = loadOrder(orderNo);
            assertEquals(CUSTOMER_ID, claimed.getUserId());
            assertEquals("CLAIMED", claimed.getClaimStatus());
            assertEquals(1, context.getBean(MallOrderClaimMapper.class)
                .selectCount(com.folypay.common.mybatis.core.query.QueryBuilder.lambda(MallOrderClaim.class)
                    .eq(MallOrderClaim::getOrderId, claimed.getOrderId()).build()));
            com.folypay.mall.api.domain.RemoteInstallmentFileOwnershipVo ownership =
                remoteMallService.getInstallmentFileOwnership(orderNo);
            assertEquals(orderNo, ownership.getMallOrderNo());
            assertEquals(CUSTOMER_ID, ownership.getCustomerUserId());

            // 3) 首次有效资料保存建草稿响应未知，按订单号恢复原申请，不创建第二份申请。
            RemoteCreditGrantStateVo pending = creditJourney.state(orderNo);
            assertEquals("FILL_DRAFT", pending.getNextStep());
            failDraftCreateOnce.set(true);
            RemoteCreditVersionVo recovered = creditJourney.saveDraft(orderNo, submitBo("DRAFT-1", "Ana López"));
            assertEquals("CA-1", recovered.getApplyNo());
            assertEquals(1, createDraftCalls.get());
            assertEquals("CA-1", loadOrder(orderNo).getCreditApplyNo());
            assertEquals("Ana López", loadOrder(orderNo).getContactName());
            assertEquals(orderNo, draftCreateRequests.getFirst().getRequestId());
            RemoteCreditVersionVo saved = creditJourney.saveDraft(orderNo, submitBo("DRAFT-2", "Ana López"));
            assertEquals(2, saved.getVersion());
            assertEquals(1, createDraftCalls.get());
            assertEquals(1, saveDraftCalls.get());

            // 4) 风控通过后先拦截未选方案确认，再选首付/期数、确认并签署。
            PurchaseCreditConfirmBo confirm = confirmBo();
            ServiceException beforeSelection = assertThrows(ServiceException.class,
                () -> creditJourney.confirmOffer(orderNo, confirm));
            assertEquals("请先选择首付与期数方案，再确认授信方案", beforeSelection.getMessage());
            assertEquals(0, confirmOfferCalls.get());
            PurchaseCreditSelectBo select = new PurchaseCreditSelectBo();
            select.setRequestId("SELECT-1");
            select.setDownPayment(new BigDecimal("2500"));
            select.setTerm(12);
            RemoteCreditActionVo offer = creditJourney.selectOffer(orderNo, select);
            assertEquals(0, new BigDecimal("7500").compareTo(offer.getAdjustedAmount()));
            assertEquals(1, selectOfferCalls.get());
            assertEquals("CUSTOMER", selectRequests.getFirst().getActorType());
            assertEquals(orderNo, selectRequests.getFirst().getMallOrderNo());
            assertEquals("CA-1", selectRequests.getFirst().getCreditApplyNo());
            MallOrder selected = loadOrder(orderNo);
            assertEquals(0, new BigDecimal("2500").compareTo(selected.getDownPayment()));
            assertEquals(0, new BigDecimal("7500").compareTo(selected.getInstallmentAmount()));
            assertEquals(12, selected.getInstallmentTerm());
            creditJourney.confirmOffer(orderNo, confirm);
            assertEquals(1, confirmOfferCalls.get());
            PurchaseCreditSignBo sign = signBo();
            creditJourney.signOffer(orderNo, sign);
            assertEquals(1, signOfferCalls.get());
            MallOrder signedOrder = loadOrder(orderNo);
            assertEquals("CT-1", signedOrder.getCreditContractNo());
            assertEquals("CREDIT_APPROVED", signedOrder.getStatus());

            // 5) 旧版本遗留的待授信订单在门店详情读取时按信贷已签署事实自愈；手机证据上传不要求 VIN 照片/紧急联系人/授权。
            jdbc.update("UPDATE mall_order SET status='PENDING_CREDIT', credit_contract_no=NULL WHERE order_no=?", orderNo);
            StoreWorkbenchModels.OrderSummary repaired = orderService.getOrder(orderNo);
            assertEquals("CREDIT_APPROVED", repaired.getStatus());
            assertEquals("CT-1", loadOrder(orderNo).getCreditContractNo());
            uploadRequiredEvidence(orderNo, 0);

            // 6) FOAL VIN 不一致时留在核销前并审计失败；改正后进入交付。交付确认超时按原请求查单恢复。
            ServiceException vinError = assertThrows(ServiceException.class,
                () -> pickupService.confirmPickup(orderNo, pickupRequest("PICK-1", WRONG_VIN)));
            assertEquals("VIN校验失败：渠道车辆记录不一致，请核对钢印后修改VIN重试", vinError.getMessage());
            assertEquals("CREDIT_APPROVED", loadOrder(orderNo).getStatus());
            assertEquals(1, adapter.validateVehicleCalls);
            assertEquals(0, adapter.prepareDeliveryCalls);
            assertTrue(context.getBean(StoreOperationAuditMapper.class)
                .selectList(com.folypay.common.mybatis.core.query.QueryBuilder.lambda(StoreOperationAudit.class)
                    .eq(StoreOperationAudit::getOrderId, claimed.getOrderId())
                    .eq(StoreOperationAudit::getAction, "VIN_VALIDATE_FAIL").build()).size() == 1);

            StoreWorkbenchModels.PickupRequest pickup = pickupRequest("PICK-1", VIN);
            pickup.setEmergencyContactName("Luis");
            pickup.setEmergencyContactPhone("5511111111");
            pickup.setEmergencyContactRelationship("Hermano");
            StoreWorkbenchModels.DeliveryResponse accepted = pickupService.confirmPickup(orderNo, pickup);
            assertEquals("PICK-1", accepted.getDeliveryRequestId());
            assertEquals(2, adapter.validateVehicleCalls);
            assertEquals(1, adapter.prepareDeliveryCalls);
            assertEquals(1, adapter.confirmDeliveryCalls);
            assertEquals("SUCCESS", loadOrder(orderNo).getDownPaymentStatus());
            assertNotNull(loadOrder(orderNo).getDeliverTime());
            assertEquals("PROCESSING", context.getBean(StoreDeliveryRequestMapper.class).selectOne(
                com.folypay.common.mybatis.core.query.QueryBuilder.lambda(StoreDeliveryRequest.class)
                    .eq(StoreDeliveryRequest::getOrderId, claimed.getOrderId())
                    .eq(StoreDeliveryRequest::getDeliveryRequestId, "PICK-1").build()).getCurrentStatus());

            // 7) 定时恢复按原交付请求查单，不重复建单或重复用信；放款成功回写为还款中。
            deliveryService.recoverPending(10);
            assertEquals(1, adapter.queryDeliveryCalls);
            assertEquals(1, adapter.confirmDeliveryCalls);
            assertEquals(1, applyLoanCalls.get());
            assertEquals("DISBURSING", loadOrder(orderNo).getStatus());
            StoreDeliveryRequest recoveredDelivery = context.getBean(StoreDeliveryRequestMapper.class).selectOne(
                com.folypay.common.mybatis.core.query.QueryBuilder.lambda(StoreDeliveryRequest.class)
                    .eq(StoreDeliveryRequest::getOrderId, claimed.getOrderId())
                    .eq(StoreDeliveryRequest::getDeliveryRequestId, "PICK-1").build());
            assertEquals("PROCESSING", recoveredDelivery.getCurrentStatus());
            assertEquals("SNAIL_JOB_RECOVERY", recoveredDelivery.getRecoveryReason());
            MallOrderOrder loanResult = new MallOrderOrder(orderNo);
            remoteMallService.notifyLoanResult(loanResult.toResult("SUCCESS", "BILL-1"));
            MallOrder repaid = loadOrder(orderNo);
            assertEquals("REPAYING", repaid.getStatus());
            assertEquals("BILL-1", repaid.getBillNo());
            assertEquals(VIN, repaid.getVehicleVin());
            assertEquals(1, applyLoanCalls.get());
            assertEquals(1, adapter.createdRequests.size());
            assertEquals(1, adapter.preparedDeliveryRequests.size());
            assertEquals(0, adapter.confirmedDeliveryRequests.size());
            assertEquals(1, createDraftCalls.get());
            verify(foalOutboxService, atLeastOnce()).enqueueVehicleDelivered(eq(orderNo), eq("PICK-1"), any());
            StoreWorkbenchModels.TimelineResponse timeline = orderService.timeline(orderNo);
            assertEquals(8, timeline.getEntries().size());
            assertTrue(timeline.getEntries().stream()
                .anyMatch(entry -> "PICKUP_COMPLETED".equals(entry.getCode()) && entry.isReached()));
        }
    }

    private void stubCreditService() {
        when(mallCreditService.getCreditGrantState(anyString(), anyLong())).thenAnswer(invocation -> {
            if (!draftPersisted.get()) {
                return null;
            }
            return creditState();
        });
        when(mallCreditService.createCreditDraft(any())).thenAnswer(invocation -> {
            RemoteCreditDraftCreateBo request = invocation.getArgument(0);
            draftCreateRequests.add(request);
            createDraftCalls.incrementAndGet();
            draftPersisted.set(true);
            if (failDraftCreateOnce.getAndSet(false)) {
                throw new IllegalStateException("credit draft response timeout");
            }
            return version(1, "CA-1");
        });
        when(mallCreditService.getCreditVersionByRequest(anyString(), eq(CUSTOMER_ID), anyString()))
            .thenAnswer(invocation -> version(1, "CA-1"));
        when(mallCreditService.saveCreditDraft(any())).thenAnswer(invocation -> {
            saveDraftCalls.incrementAndGet();
            return version(2, "CA-1");
        });
        when(mallCreditService.selectCreditOffer(any())).thenAnswer(invocation -> {
            RemoteCreditOfferSelectBo request = invocation.getArgument(0);
            selectRequests.add(request);
            selectOfferCalls.incrementAndGet();
            RemoteCreditActionVo action = new RemoteCreditActionVo();
            action.setActionRequestId(request.getRequestId());
            action.setStatus("SUCCESS");
            action.setAdjustedAmount(new BigDecimal("10000").subtract(request.getDownPayment()));
            action.setAdjustedTerm(request.getTerm());
            return action;
        });
        when(mallCreditService.confirmCreditOffer(any())).thenAnswer(invocation -> {
            confirmOfferCalls.incrementAndGet();
            RemoteCreditActionVo action = new RemoteCreditActionVo();
            action.setStatus("SUCCESS");
            return action;
        });
        when(mallCreditService.signCreditOfferContract(any())).thenAnswer(invocation -> {
            signOfferCalls.incrementAndGet();
            signed.set(true);
            RemoteCreditActionVo action = new RemoteCreditActionVo();
            action.setStatus("SUCCESS");
            return action;
        });
        when(mallCreditService.applyInstallmentLoan(any())).thenAnswer(invocation -> {
            applyLoanCalls.incrementAndGet();
            RemoteLoanApplyVo result = new RemoteLoanApplyVo();
            result.setStatus("ACCEPTED");
            result.setBizStatus("APPLYING");
            return result;
        });
    }

    private RemoteCreditGrantStateVo creditState() {
        LocalDateTime now = LocalDateTime.now();
        RemoteCreditGrantStateVo state = new RemoteCreditGrantStateVo();
        state.setApplyNo("CA-1");
        state.setLatestVersion(2);
        state.setLatestVersionStatus("OFFERED");
        state.setRiskFinal(true);
        state.setRiskResult("PASS");
        state.setRiskProcessStatus("SUCCESS");
        state.setSubmittedTime(now.minusMinutes(5));
        state.setRiskPassedTime(now.minusMinutes(4));
        state.setOfferId(99L);
        state.setOfferVersion(1);
        state.setOfferTime(now.minusMinutes(3));
        state.setSigned(signed.get());
        state.setSignedTime(signed.get() ? now.minusMinutes(2) : null);
        state.setContractEffective(signed.get());
        state.setContractNo(signed.get() ? "CT-1" : null);
        state.setNextStep(signed.get() ? "DELIVERY" : "CONFIRM");
        state.setProfileSaved(true);
        state.setGoodsPrice(new BigDecimal("10000"));
        state.setCanSelectPlan(true);
        state.setCurpLast4("1234");
        return state;
    }

    private RemoteCreditVersionVo version(int version, String applyNo) {
        RemoteCreditVersionVo vo = new RemoteCreditVersionVo();
        vo.setApplyNo(applyNo);
        vo.setVersion(version);
        vo.setStatus("DRAFT");
        return vo;
    }

    private void uploadCustomerRequiredEvidence(String orderNo) {
        StoreWorkbenchModels.VehicleEvidenceRequest request = new StoreWorkbenchModels.VehicleEvidenceRequest();
        request.setExpectedVersion(0);
        Map<String, String> images = new LinkedHashMap<>();
        for (String type : List.of("STAMP", "FRONT", "REAR", "LEFT", "RIGHT")) {
            images.put(type, "oss://store/evidence/" + orderNo + "/" + type
                + "/0123456789abcdef0123456789abcdef.enc");
        }
        request.setImages(images);
        StoreWorkbenchModels.VehicleEvidenceResponse response =
            creditJourney.saveVehicleEvidence(orderNo, request);
        assertEquals(1, response.getVersion());
        assertTrue(response.getMissingItems().isEmpty());
        assertTrue(response.getImages().keySet().containsAll(List.of("STAMP", "FRONT", "REAR", "LEFT", "RIGHT")));
    }

    private void uploadRequiredEvidence(String orderNo, int expectedVersion) {
        StoreWorkbenchModels.EvidenceRequest request = new StoreWorkbenchModels.EvidenceRequest();
        request.setOrderNo(orderNo);
        request.setExpectedVersion(expectedVersion);
        Map<String, String> images = new LinkedHashMap<>();
        for (String type : List.of("STAMP", "FRONT", "REAR", "LEFT", "RIGHT")) {
            images.put(type, "oss://store/evidence/" + orderNo + "/" + type
                + "/0123456789abcdef0123456789abcdef.enc");
        }
        request.setImages(images);
        StoreWorkbenchModels.EvidenceResponse response = evidenceService.saveEvidence(orderNo, request, false);
        assertEquals(expectedVersion + 1, response.getVersion());
        assertNull(response.getVin());
        assertTrue(response.getImages().keySet().containsAll(List.of("STAMP", "FRONT", "REAR", "LEFT", "RIGHT")));
    }

    private StoreWorkbenchModels.OrderCreateRequest createRequest(String requestId, String payType) {
        StoreWorkbenchModels.OrderCreateRequest request = new StoreWorkbenchModels.OrderCreateRequest();
        request.setRequestId(requestId);
        request.setGoodsId(GOODS_ID);
        request.setQuantity(1);
        request.setCustomerPhone(PHONE);
        request.setCustomerPhoneConfirm(PHONE);
        request.setPayType(payType);
        return request;
    }

    private StoreWorkbenchModels.PickupRequest pickupRequest(String requestId, String vin) {
        StoreWorkbenchModels.PickupRequest request = new StoreWorkbenchModels.PickupRequest();
        request.setDeliveryRequestId(requestId);
        request.setVin(vin);
        request.setIdentityConfirmed(true);
        request.setDownPaymentConfirmed(true);
        return request;
    }

    private AppInstallmentSubmitBo submitBo(String requestId, String customerName) {
        RemoteApplyMessage message = new RemoteApplyMessage();
        ApplyHeader header = new ApplyHeader();
        message.setHeader(header);
        ApplyInfo applyInfo = new ApplyInfo();
        message.setApplyInfo(applyInfo);
        CustomerBasicInfo customer = new CustomerBasicInfo();
        customer.setCustomerName(customerName);
        customer.setMobile("+525512345678");
        customer.setCurp("XAXX010101HDFXXX01");
        message.setCustomerInfo(customer);
        AppInstallmentSubmitBo bo = new AppInstallmentSubmitBo();
        bo.setRequestId(requestId);
        bo.setApplication(message);
        return bo;
    }

    private PurchaseCreditConfirmBo confirmBo() {
        PurchaseCreditConfirmBo bo = new PurchaseCreditConfirmBo();
        bo.setRequestId("CONFIRM-1");
        bo.setOfferId(99L);
        bo.setOfferVersion(1);
        return bo;
    }

    private PurchaseCreditSignBo signBo() {
        PurchaseCreditSignBo bo = new PurchaseCreditSignBo();
        bo.setRequestId("SIGN-1");
        bo.setOfferId(99L);
        bo.setOfferVersion(1);
        bo.setContractId(88L);
        bo.setContractVersion(1);
        bo.setEvidenceResourceRef("oss://store/contract/CT-1.pdf");
        bo.setEvidenceSha256("a".repeat(64));
        return bo;
    }

    private MallOrder loadOrder(String orderNo) {
        return orderMapper.selectOne(com.folypay.common.mybatis.core.query.QueryBuilder.lambda(MallOrder.class)
            .eq(MallOrder::getOrderNo, orderNo).build());
    }

    private static void seedCatalog(JdbcTemplate jdbc) {
        jdbc.update("INSERT INTO mall_store(store_id,name_es,name_zh,name_en,iva_rate,support_pickup,status,"
                + "sort_order,del_flag,create_time) VALUES(?,?,?,?,?,?,?,?,?,?)",
            STORE_ID, "Sucursal Centro", "中心门店", "Downtown", new BigDecimal("16"), "1",
            EnableStatusEnum.ENABLE.getCode(), 0, "0", Timestamp.valueOf(LocalDateTime.now()));
        jdbc.update("INSERT INTO mall_goods(goods_id,name_es,name_zh,name_en,price,min_down_payment,stock_quantity,"
                + "status,currency,del_flag,create_time) VALUES(?,?,?,?,?,?,?,?,?,?,?)",
            GOODS_ID, "Auto Demo", "展示车", "Demo Car", new BigDecimal("10000"), new BigDecimal("2000"),
            5, GoodsStatusEnum.ON_SHELF.getCode(), "MXN", "0", Timestamp.valueOf(LocalDateTime.now()));
    }

    private static void resetSchema(JdbcTemplate jdbc) {
        jdbc.execute("DROP ALL OBJECTS");
        for (Class<?> type : List.of(MallOrder.class, MallOrderItem.class, MallGoods.class, MallStore.class,
            StoreOrderRequest.class, MallOrderClaim.class, StoreEvidence.class, StoreDeliveryRequest.class,
            StoreOutbox.class, StoreOperationAudit.class)) {
            TableName tableName = type.getAnnotation(TableName.class);
            List<String> columns = new ArrayList<>();
            for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
                for (Field field : current.getDeclaredFields()) {
                    if (Modifier.isStatic(field.getModifiers()) || Modifier.isTransient(field.getModifiers())) continue;
                    TableField tableField = field.getAnnotation(TableField.class);
                    if (tableField != null && !tableField.exist()) continue;
                    TableId tableId = field.getAnnotation(TableId.class);
                    String column = tableId != null && !tableId.value().isBlank() ? tableId.value()
                        : tableField != null && !tableField.value().isBlank() ? tableField.value()
                        : field.getName().replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase();
                    String sqlType;
                    if (field.getType() == Long.class || field.getType() == long.class) sqlType = "BIGINT";
                    else if (field.getType() == Integer.class || field.getType() == int.class) sqlType = "INT";
                    else if (field.getType() == BigDecimal.class) sqlType = "DECIMAL(38,10)";
                    else if (field.getType() == LocalDateTime.class) sqlType = "TIMESTAMP";
                    else if (field.getType() == Boolean.class || field.getType() == boolean.class) sqlType = "BOOLEAN";
                    else if (field.getType() == String.class) sqlType = "VARCHAR(10000)";
                    else throw new IllegalArgumentException("Unsupported H2 field " + field);
                    columns.add(column + " " + sqlType
                        + (tableId != null ? " PRIMARY KEY" : "")
                        + ("delFlag".equals(field.getName()) ? " DEFAULT '0'" : "")
                        + ("version".equals(field.getName()) ? " DEFAULT 0" : ""));
                }
            }
            jdbc.execute("CREATE TABLE " + tableName.value() + " (" + String.join(", ", columns) + ")");
        }
        jdbc.execute("CREATE UNIQUE INDEX uk_h2_order_no ON mall_order(order_no)");
        jdbc.execute("CREATE UNIQUE INDEX uk_h2_claim_order ON mall_order_claim(order_id)");
        jdbc.execute("CREATE UNIQUE INDEX uk_h2_evidence_version ON store_evidence(order_id, version)");
        jdbc.execute("CREATE UNIQUE INDEX uk_h2_delivery_request ON store_delivery_request(order_id, delivery_request_id)");
    }

    private static final class MallOrderOrder {
        private final String orderNo;
        private MallOrderOrder(String orderNo) { this.orderNo = orderNo; }
        private com.folypay.mall.api.domain.RemoteInstallmentLoanResultBo toResult(String result, String billNo) {
            com.folypay.mall.api.domain.RemoteInstallmentLoanResultBo bo =
                new com.folypay.mall.api.domain.RemoteInstallmentLoanResultBo();
            bo.setOrderNo(orderNo);
            bo.setLoanRequestId("PICK-1");
            bo.setResult(result);
            bo.setBillNo(billNo);
            return bo;
        }
    }

    static class FailingFoalAdapter implements StoreChannelAdapter {
        int validatePrerequisitesCalls;
        int prepareOrderCalls;
        int createOrderCalls;
        int validateVehicleCalls;
        int prepareDeliveryCalls;
        int confirmDeliveryCalls;
        int queryDeliveryCalls;
        boolean failCreateOnce;
        boolean failConfirmDeliveryOnce;
        String validVin;
        final Map<String, String> pendingCreate = new ConcurrentHashMap<>();
        final Set<String> createdRequests = ConcurrentHashMap.newKeySet();
        final Set<String> preparedDeliveryRequests = ConcurrentHashMap.newKeySet();
        final Set<String> confirmedDeliveryRequests = ConcurrentHashMap.newKeySet();

        @Override public String channel() { return "FOAL"; }
        @Override public RemoteStoreEmployeeAuthVo authenticateEmployee(RemoteStoreEmployeeLoginBo request) { return null; }
        @Override public void validateOrderPrerequisites(Long goodsId, Long storeId, Long employeeId) {
            validatePrerequisitesCalls++;
        }
        @Override public void prepareOrder(String orderNo, String requestId) {
            prepareOrderCalls++;
            pendingCreate.putIfAbsent(orderNo, requestId);
        }
        @Override public StoreChannelResult createOrder(String orderNo, String requestId) {
            createOrderCalls++;
            if (failCreateOnce) {
                failCreateOnce = false;
                throw new IllegalStateException("FOAL create timeout");
            }
            createdRequests.add(requestId);
            return result("SUCCESS");
        }
        void recoverPendingCreate() {
            for (Map.Entry<String, String> pending : pendingCreate.entrySet()) {
                if (!createdRequests.contains(pending.getValue())) {
                    createOrder(pending.getKey(), pending.getValue());
                }
            }
        }
        @Override public boolean validateVehicle(String orderNo, String vin) {
            validateVehicleCalls++;
            return validVin != null && validVin.equals(vin);
        }
        @Override public void prepareDelivery(String orderNo, String deliveryRequestId) {
            prepareDeliveryCalls++;
            preparedDeliveryRequests.add(deliveryRequestId);
        }
        @Override public StoreChannelResult confirmDelivery(String orderNo, String deliveryRequestId) {
            confirmDeliveryCalls++;
            if (failConfirmDeliveryOnce) {
                failConfirmDeliveryOnce = false;
                throw new IllegalStateException("FOAL delivery timeout");
            }
            boolean added = confirmedDeliveryRequests.add(deliveryRequestId);
            return result(added ? "SUCCESS" : "SUCCESS");
        }
        @Override public StoreChannelResult queryDelivery(String orderNo, String deliveryRequestId) {
            queryDeliveryCalls++;
            return result("SUCCESS");
        }
        private StoreChannelResult result(String status) {
            StoreChannelResult result = new StoreChannelResult();
            result.setStatus(status);
            return result;
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement(proxyTargetClass = true)
    @MapperScan({"com.folypay.mall.mapper", "com.folypay.mall.store.mapper"})
    static class TestConfig {
        @Bean DataSource dataSource() { return new DriverManagerDataSource(URL, "sa", ""); }
        @Bean JdbcTemplate jdbc(DataSource ds) { return new JdbcTemplate(ds); }
        @Bean SpringUtils springUtils() { return new SpringUtils(); }
        @Bean PlatformTransactionManager transactionManager(DataSource ds) { return new DataSourceTransactionManager(ds); }
        @Bean JsonMapper jsonMapper() { return JsonMapper.builder().build(); }
        @Bean io.github.linpeilie.Converter converter() {
            io.github.linpeilie.Converter converter = Mockito.mock(io.github.linpeilie.Converter.class);
            when(converter.convert(ArgumentMatchers.<Object>any(), ArgumentMatchers.<Class<Object>>any())).thenAnswer(invocation -> {
                Object source = invocation.getArgument(0);
                Class<?> targetClass = invocation.getArgument(1);
                Object target = targetClass.getDeclaredConstructor().newInstance();
                org.springframework.beans.BeanUtils.copyProperties(source, target);
                return target;
            });
            return converter;
        }
        @Bean StoreWorkbenchProperties properties() { return new StoreWorkbenchProperties(); }
        @Bean MallInstallmentProperties installmentProperties() {
            MallInstallmentProperties properties = new MallInstallmentProperties();
            properties.getJourney().setEnabled(true);
            return properties;
        }
        @Bean MallPurchaseProperties purchaseProperties() { return new MallPurchaseProperties(); }
        @Bean StoreAccessService accessService() { return Mockito.mock(StoreAccessService.class); }
        @Bean MallCreditService mallCreditService() { return Mockito.mock(MallCreditService.class); }
        @Bean InstallmentProfileValidator profileValidator() { return Mockito.mock(InstallmentProfileValidator.class); }
        @Bean PurchaseOutboxDispatcher outboxDispatcher() { return Mockito.mock(PurchaseOutboxDispatcher.class); }
        @Bean FoalOutboxService foalOutboxService() { return Mockito.mock(FoalOutboxService.class); }
        @Bean RemoteUserService remoteUserService() { return Mockito.mock(RemoteUserService.class); }
        @Bean FailingFoalAdapter adapter() { return new FailingFoalAdapter(); }
        @Bean StoreAuditService auditService(StoreOperationAuditMapper mapper) { return new StoreAuditService(mapper); }
        @Bean MallPurchaseProcessMapper purchaseProcessMapper() { return Mockito.mock(MallPurchaseProcessMapper.class); }
        @Bean MallCollectionOrderMapper collectionMapper() { return Mockito.mock(MallCollectionOrderMapper.class); }
        @Bean MallOrderDeliveryMapper purchaseDeliveryMapper() { return Mockito.mock(MallOrderDeliveryMapper.class); }
        @Bean SqlSessionFactory sqlSessionFactory(DataSource ds) throws Exception {
            MybatisConfiguration configuration = new MybatisConfiguration();
            configuration.setMapUnderscoreToCamelCase(true);
            GlobalConfigUtils.setGlobalConfig(configuration, new GlobalConfig()
                .setDbConfig(new GlobalConfig.DbConfig()).setSqlInjector(new DefaultSqlInjector()));
            MybatisSqlSessionFactoryBean factory = new MybatisSqlSessionFactoryBean();
            factory.setDataSource(ds);
            factory.setConfiguration(configuration);
            MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
            interceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());
            factory.setPlugins(interceptor);
            return factory.getObject();
        }
        @Bean MallOrderServiceImpl mallOrderService(MallOrderMapper orders, MallOrderItemMapper items,
                                                    MallGoodsMapper goods, MallCreditService credit) {
            return new MallOrderServiceImpl(orders, items, goods, credit);
        }
        @Bean AppOrderServiceImpl appOrderService(MallOrderMapper orders, MallOrderItemMapper items,
                                                  MallGoodsMapper goods, MallStoreMapper stores,
                                                  MallOrderServiceImpl orderService, MallCreditService credit,
                                                  MallInstallmentProperties installmentProperties) {
            return new AppOrderServiceImpl(orders, items, goods, stores, orderService, credit, installmentProperties);
        }
        @Bean StoreOrderService orderService(StoreAccessService access, StoreOrderRequestMapper requests,
                                             MallOrderMapper orders, MallPurchaseProcessMapper processMapper,
                                             MallOrderItemMapper itemMapper, MallCollectionOrderMapper collectionMapper,
                                             MallOrderDeliveryMapper purchaseDeliveryMapper,
                                             MallOrderServiceImpl mallOrderService, AppOrderServiceImpl appOrderService,
                                             StoreAuditService audits, StoreWorkbenchProperties props,
                                             FailingFoalAdapter adapter, MallCreditService credit,
                                             MallGoodsMapper goods, PlatformTransactionManager tx) {
            StoreOrderService service = new StoreOrderService(access, requests, orders, processMapper, itemMapper,
                collectionMapper, purchaseDeliveryMapper, mallOrderService, appOrderService, audits, props,
                List.of(adapter));
            ReflectionTestUtils.setField(service, "transactionManager", tx);
            ReflectionTestUtils.setField(service, "mallCreditService", credit);
            ReflectionTestUtils.setField(service, "goodsMapper", goods);
            return service;
        }
        @Bean StoreAssistedClaimService claimService(MallOrderMapper orders, MallOrderItemMapper items,
                                                     MallOrderClaimMapper claims, StoreOrderRequestMapper requests,
                                                     FailingFoalAdapter adapter, StoreWorkbenchProperties props,
                                                     RemoteUserService remoteUserService, StoreAuditService audits,
                                                     PlatformTransactionManager tx) {
            StoreAssistedClaimService service = new StoreAssistedClaimService(orders, items, claims, requests,
                List.of(adapter), props);
            ReflectionTestUtils.setField(service, "remoteUserService", remoteUserService);
            ReflectionTestUtils.setField(service, "transactionManager", tx);
            ReflectionTestUtils.setField(service, "auditService", audits);
            return service;
        }
        @Bean StoreEvidenceService evidenceService(StoreAccessService access, StoreOrderService orders,
                                                    StoreEvidenceMapper evidence, StoreWorkbenchProperties props,
                                                    StoreAuditService audits, JsonMapper json,
                                                    FailingFoalAdapter adapter,
                                                    MallCollectionOrderMapper collectionMapper) {
            return new StoreEvidenceService(access, orders, evidence, props, audits, json,
                List.of(adapter), collectionMapper);
        }
        @Bean StoreDeliveryService deliveryService(StoreAccessService access, StoreOrderService orders,
                                                    StoreEvidenceService evidence, StoreEvidenceMapper evidenceMapper,
                                                    StoreDeliveryRequestMapper deliveries, StoreOutboxMapper outbox,
                                                    MallOrderMapper ordersMapper, MallOrderServiceImpl mall,
                                                    StoreAuditService audits, FailingFoalAdapter adapter,
                                                    FoalOutboxService foalOutbox, StoreWorkbenchProperties props,
                                                    PlatformTransactionManager tx) {
            StoreDeliveryService service = new StoreDeliveryService(access, orders, evidence, evidenceMapper,
                deliveries, outbox, ordersMapper, mall, audits, List.of(adapter), foalOutbox, props);
            ReflectionTestUtils.setField(service, "transactionManager", tx);
            return service;
        }
        @Bean StorePickupService pickupService(StoreAccessService access, StoreOrderService orders,
                                               StoreEvidenceService evidence, StoreEvidenceMapper evidenceMapper,
                                               StoreDeliveryService deliveries,
                                               StoreDeliveryRequestMapper deliveryRequests, MallOrderMapper ordersMapper,
                                               StoreAuditService audits, FailingFoalAdapter adapter,
                                               StoreWorkbenchProperties props) {
            return new StorePickupService(access, orders, evidence, evidenceMapper, deliveries, deliveryRequests,
                ordersMapper, audits, List.of(adapter), props);
        }
        @Bean PurchaseCreditJourneyService creditJourney(MallPurchaseProperties purchaseProps, MallOrderMapper orders,
                                                         MallOrderItemMapper items, MallGoodsMapper goods,
                                                         MallCreditService credit, MallOrderServiceImpl orderService,
                                                         InstallmentProfileValidator validator,
                                                         PurchaseOutboxDispatcher dispatcher,
                                                         StoreEvidenceService evidence,
                                                         StoreWorkbenchProperties props) {
            PurchaseCreditJourneyService service = Mockito.spy(new PurchaseCreditJourneyService(purchaseProps,
                orders, items, goods, credit, orderService, validator, dispatcher, evidence));
            ReflectionTestUtils.setField(service, "storeProperties", props);
            return service;
        }
        @Bean RemoteMallServiceImpl remoteMallService(MallOrderMapper orders, MallOrderServiceImpl mall) {
            return new RemoteMallServiceImpl(orders, mall);
        }
    }
}

package com.folypay.mall.evidence.service;

import cn.dev33.satoken.stp.StpUtil;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.credit.api.domain.RemoteOrderEvidenceAssetVo;
import com.folypay.mall.credit.MallCreditService;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.enums.PayTypeEnum;
import com.folypay.mall.evidence.domain.vo.OrderEvidenceAssetVo;
import com.folypay.mall.evidence.domain.vo.OrderEvidenceCatalogVo;
import com.folypay.mall.evidence.domain.vo.OrderEvidenceCategoryVo;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.store.domain.StoreEvidence;
import com.folypay.mall.store.mapper.StoreEvidenceMapper;
import com.folypay.mall.store.service.StoreAccessService;
import com.folypay.mall.store.service.StoreOrderService;
import com.folypay.mall.store.service.StoreSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 订单影像证据目录聚合与访问审计，门店限本店订单，后台要求独立影像查询权限。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderEvidenceService {

    public static final String ACTOR_STORE = "STORE";
    public static final String ACTOR_ADMIN = "ADMIN";
    public static final String STATE_AVAILABLE = "AVAILABLE";
    public static final String STATE_UNAVAILABLE = "UNAVAILABLE";
    public static final String REASON_MISSING = "MISSING";
    public static final String REASON_UNSUPPORTED = "UNSUPPORTED";
    public static final String REASON_PREVIEW_FAILED = "PREVIEW_FAILED";
    public static final String ADMIN_EVIDENCE_PERMISSION = "mall:order:evidence:query";

    private static final List<String> CATEGORY_ORDER =
        List.of("IDENTITY_DOCUMENT", "LIVENESS", "SIGNATURE", "VEHICLE");
    private static final List<String> CREDIT_CODES =
        List.of("INE_FRONT", "INE_BACK", "LIVENESS", "FACE_MATCH", "SIGNATURE");
    private static final List<String> VEHICLE_CODES = List.of("VIN", "STAMP", "FRONT", "REAR", "LEFT", "RIGHT");

    private final StoreAccessService accessService;
    private final StoreOrderService storeOrderService;
    private final StoreEvidenceMapper evidenceMapper;
    private final MallOrderMapper orderMapper;
    private final MallCreditService mallCreditService;
    private final OrderEvidencePreviewClient previewClient;
    private final OrderEvidenceAccessAuditService auditService;
    private final JsonMapper jsonMapper;

    /** 门店员工查看本店订单全部类别影像，目录查询与预览签发均写访问日志。 */
    public OrderEvidenceCatalogVo storeCatalog(String orderNo) {
        StoreSession session = null;
        try {
            session = accessService.require("store:evidence:list");
            MallOrder order = storeOrderService.requireOrder(orderNo, session.storeId());
            OrderEvidenceCatalogVo catalog = buildCatalog(order, ACTOR_STORE, session.employeeId(), session.storeId());
            safeAudit(ACTOR_STORE, session.employeeId(), session.storeId(), order.getOrderNo(), null, null,
                "LIST", true, "ok");
            return catalog;
        } catch (RuntimeException exception) {
            safeAudit(ACTOR_STORE, session == null ? null : session.employeeId(),
                session == null ? null : session.storeId(), orderNo, null, null, "LIST", false,
                exception.getMessage());
            throw exception;
        }
    }

    /** 后台订单详情查看影像目录，校验独立影像查询权限并记录允许与拒绝访问。 */
    public OrderEvidenceCatalogVo adminCatalog(Long orderId) {
        Long actorId = currentAdminId();
        MallOrder order = orderId == null ? null : orderMapper.selectById(orderId);
        String orderNo = order == null ? String.valueOf(orderId) : order.getOrderNo();
        Long storeId = order == null ? null : order.getStoreId();
        if (!hasAdminEvidencePermission()) {
            safeAudit(ACTOR_ADMIN, actorId, storeId, orderNo, null, null, "LIST", false,
                "missing " + ADMIN_EVIDENCE_PERMISSION);
            throw new ServiceException("无权限查看订单影像");
        }
        if (order == null) {
            safeAudit(ACTOR_ADMIN, actorId, null, orderNo, null, null, "LIST", false, "order not found");
            throw new ServiceException("订单不存在");
        }
        try {
            OrderEvidenceCatalogVo catalog = buildCatalog(order, ACTOR_ADMIN, actorId, storeId);
            safeAudit(ACTOR_ADMIN, actorId, storeId, order.getOrderNo(), null, null, "LIST", true, "ok");
            return catalog;
        } catch (RuntimeException exception) {
            safeAudit(ACTOR_ADMIN, actorId, storeId, order.getOrderNo(), null, null, "LIST", false,
                exception.getMessage());
            throw exception;
        }
    }

    protected Long currentAdminId() {
        return LoginHelper.getUserId();
    }

    protected boolean hasAdminEvidencePermission() {
        return LoginHelper.isSuperAdmin() || StpUtil.hasPermission(ADMIN_EVIDENCE_PERMISSION);
    }

    private OrderEvidenceCatalogVo buildCatalog(MallOrder order, String actorType, Long actorId, Long storeId) {
        List<Draft> drafts = new ArrayList<>();
        if (PayTypeEnum.INSTALLMENT.getCode().equals(order.getPayType())) {
            drafts.addAll(creditDrafts(order));
        }
        drafts.addAll(vehicleDrafts(order));
        Map<String, OrderEvidenceCategoryVo> categories = new LinkedHashMap<>();
        for (Draft draft : drafts) {
            OrderEvidenceAssetVo asset = new OrderEvidenceAssetVo();
            asset.setCategory(draft.category());
            asset.setCode(draft.code());
            asset.setState(draft.state());
            asset.setUnavailableReason(draft.unavailableReason());
            asset.setCapturedAt(draft.capturedAt());
            if (STATE_AVAILABLE.equals(draft.state()) && StringUtils.isNotBlank(draft.resourceRef())) {
                try {
                    asset.setPreviewUrl(previewClient.createPreviewUrl(order.getOrderNo(), draft.resourceRef()));
                    safeAudit(actorType, actorId, storeId, order.getOrderNo(), draft.category(), draft.code(),
                        "PREVIEW", true, "ok");
                } catch (RuntimeException exception) {
                    asset.setState(STATE_UNAVAILABLE);
                    asset.setUnavailableReason(REASON_PREVIEW_FAILED);
                    safeAudit(actorType, actorId, storeId, order.getOrderNo(), draft.category(), draft.code(),
                        "PREVIEW", false, exception.getMessage());
                }
            }
            categories.computeIfAbsent(draft.category(), key -> {
                OrderEvidenceCategoryVo category = new OrderEvidenceCategoryVo();
                category.setCategory(key);
                category.setItems(new ArrayList<>());
                return category;
            }).getItems().add(asset);
        }
        List<OrderEvidenceCategoryVo> ordered = new ArrayList<>();
        for (String code : CATEGORY_ORDER) {
            OrderEvidenceCategoryVo category = categories.remove(code);
            if (category != null) ordered.add(category);
        }
        ordered.addAll(categories.values());
        OrderEvidenceCatalogVo catalog = new OrderEvidenceCatalogVo();
        catalog.setOrderNo(order.getOrderNo());
        catalog.setCategories(ordered);
        return catalog;
    }

    private List<Draft> creditDrafts(MallOrder order) {
        Map<String, RemoteOrderEvidenceAssetVo> remote = Map.of();
        try {
            List<RemoteOrderEvidenceAssetVo> values = mallCreditService.getOrderEvidenceAssets(order.getOrderNo());
            if (values != null) {
                remote = values.stream().filter(Objects::nonNull)
                    .filter(item -> StringUtils.isNotBlank(item.getCode()))
                    .collect(Collectors.toMap(RemoteOrderEvidenceAssetVo::getCode, Function.identity(),
                        (first, second) -> first));
            }
        } catch (RuntimeException exception) {
            log.warn("读取订单信贷影像证据失败,orderNo={},error={}", order.getOrderNo(),
                exception.getClass().getSimpleName());
        }
        List<Draft> drafts = new ArrayList<>();
        for (String code : CREDIT_CODES) {
            RemoteOrderEvidenceAssetVo item = remote.get(code);
            if (item == null) {
                drafts.add(new Draft(categoryFor(code), code, STATE_UNAVAILABLE, REASON_MISSING, null, null));
                continue;
            }
            boolean available = STATE_AVAILABLE.equals(item.getState())
                && StringUtils.isNotBlank(item.getResourceRef());
            drafts.add(new Draft(StringUtils.blankToDefault(item.getCategory(), categoryFor(code)), code,
                available ? STATE_AVAILABLE : STATE_UNAVAILABLE,
                available ? null : StringUtils.blankToDefault(item.getUnavailableReason(), REASON_MISSING),
                available ? item.getResourceRef() : null,
                item.getCapturedAt() == null ? null : item.getCapturedAt().toString()));
        }
        return drafts;
    }

    private List<Draft> vehicleDrafts(MallOrder order) {
        StoreEvidence evidence = evidenceMapper.findLatest(order.getOrderId());
        Map<String, String> images = images(evidence);
        String prefix = "oss://store/evidence/" + order.getOrderNo() + "/";
        List<Draft> drafts = new ArrayList<>();
        for (String code : VEHICLE_CODES) {
            String ref = images.get(code);
            if (StringUtils.isBlank(ref)) {
                drafts.add(new Draft("VEHICLE", code, STATE_UNAVAILABLE, REASON_MISSING, null, null));
            } else if (!ref.startsWith(prefix) || ref.contains("..")) {
                drafts.add(new Draft("VEHICLE", code, STATE_UNAVAILABLE, REASON_UNSUPPORTED, null, null));
            } else {
                drafts.add(new Draft("VEHICLE", code, STATE_AVAILABLE, null, ref, null));
            }
        }
        return drafts;
    }

    private Map<String, String> images(StoreEvidence evidence) {
        if (evidence == null || StringUtils.isBlank(evidence.getImagesJson())) {
            return Map.of();
        }
        try {
            Map<String, String> value = jsonMapper.readValue(evidence.getImagesJson(), new TypeReference<>() { });
            return value == null ? Map.of() : value;
        } catch (RuntimeException exception) {
            return Map.of();
        }
    }

    private static String categoryFor(String code) {
        return switch (code) {
            case "INE_FRONT", "INE_BACK" -> "IDENTITY_DOCUMENT";
            case "LIVENESS", "FACE_MATCH" -> "LIVENESS";
            case "SIGNATURE" -> "SIGNATURE";
            default -> "VEHICLE";
        };
    }

    private void safeAudit(String actorType, Long actorId, Long storeId, String orderNo, String category,
                           String evidenceCode, String action, boolean allowed, String reason) {
        try {
            auditService.record(actorType, actorId, storeId, orderNo, category, evidenceCode, action, allowed, reason);
        } catch (RuntimeException exception) {
            log.warn("记录订单影像访问审计失败,orderNo={},action={},error={}", orderNo, action,
                exception.getClass().getSimpleName());
        }
    }

    private record Draft(String category, String code, String state, String unavailableReason,
                         String resourceRef, String capturedAt) {
    }
}

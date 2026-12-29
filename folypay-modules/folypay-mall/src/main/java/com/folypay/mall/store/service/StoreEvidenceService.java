package com.folypay.mall.store.service;

import cn.hutool.core.util.IdUtil;
import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.mall.core.MallTime;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.enums.PayTypeEnum;
import com.folypay.mall.store.domain.StoreEvidence;
import com.folypay.mall.store.mapper.StoreEvidenceMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 版本化交付证据、空覆盖保护、公开恢复与交付前统一检查。 */
@Service
@RequiredArgsConstructor
public class StoreEvidenceService {
    private static final Set<String> IMAGE_TYPES = Set.of("VIN", "STAMP", "FRONT", "REAR", "LEFT", "RIGHT");
    private final StoreAccessService accessService;
    private final StoreOrderService orderService;
    private final StoreEvidenceMapper evidenceMapper;
    private final StoreWorkbenchProperties properties;
    private final StoreAuditService auditService;
    private final JsonMapper jsonMapper;
    private final java.util.List<StoreChannelAdapter> channelAdapters;
    private final com.folypay.mall.purchase.mapper.MallCollectionOrderMapper collectionOrderMapper;

    public StoreWorkbenchModels.EvidenceResponse getEvidence(String orderNo) {
        StoreSession session = accessService.require("store:evidence:list");
        MallOrder order = orderService.requireOrder(orderNo, session.storeId());
        return toResponse(order, evidenceMapper.findLatest(order.getOrderId()));
    }

    @Transactional(rollbackFor = Exception.class)
    public StoreWorkbenchModels.EvidenceResponse saveEvidence(String orderNo, StoreWorkbenchModels.EvidenceRequest request,
                                                               boolean correction) {
        StoreSession session = accessService.require("store:evidence:edit");
        MallOrder order = orderService.requireOrder(orderNo, session.storeId());
        StoreEvidence saved = save(order, request, correction);
        auditService.record(session, order.getOrderId(), null, correction ? "EVIDENCE_CORRECT" : "EVIDENCE_SAVE",
            saved.getVersion(), null, saved.getStatus(), null, "immutable version appended");
        return toResponse(order, saved);
    }

    /** 上传控制器先校验会话绑定订单，再进入同一版本化保存主链。 */
    @Transactional(rollbackFor = Exception.class)
    public StoreWorkbenchModels.EvidenceResponse saveUploadEvidence(MallOrder order,
                                                                     StoreWorkbenchModels.EvidenceRequest request) {
        StoreEvidence saved = save(order, request, false);
        auditService.record(new StoreSession(null, order.getStoreId(), Set.of()), order.getOrderId(), null,
            "EVIDENCE_SAVE_UPLOAD", saved.getVersion(), saved.getPreviousVersion() == null ? null : "DRAFT",
            saved.getStatus(), null, "bound public upload session");
        return toResponse(order, saved);
    }

    public StoreWorkbenchModels.EvidenceResponse publicEvidence(MallOrder order) {
        return toResponse(order, evidenceMapper.findLatest(order.getOrderId()));
    }

    /** 客户本人在 H5 上传车辆照片，沿用不可变证据版本与受控存储引用校验。 */
    @Transactional(rollbackFor = Exception.class)
    public StoreWorkbenchModels.VehicleEvidenceResponse saveCustomerVehicleEvidence(
        MallOrder order, StoreWorkbenchModels.VehicleEvidenceRequest request) {
        if (request == null || request.getExpectedVersion() == null || request.getImages() == null
            || request.getImages().values().stream().allMatch(StringUtils::isBlank)) {
            throw new ServiceException("请选择要上传的车辆照片");
        }
        StoreWorkbenchModels.EvidenceRequest evidenceRequest = new StoreWorkbenchModels.EvidenceRequest();
        evidenceRequest.setExpectedVersion(request.getExpectedVersion());
        evidenceRequest.setImages(request.getImages());
        boolean assisted = isAssisted(order);
        if (!assisted) {
            if (StringUtils.isBlank(order.getVehicleVin())) {
                throw new ServiceException("订单车辆VIN尚未确认，暂不能保存车辆照片");
            }
            evidenceRequest.setVin(order.getVehicleVin());
        }
        StoreEvidence saved = save(order, evidenceRequest, false);
        auditService.record(new StoreSession(null, order.getStoreId(), Set.of()), order.getOrderId(), null,
            "EVIDENCE_SAVE_CUSTOMER", saved.getVersion(),
            saved.getPreviousVersion() == null ? null : "DRAFT", saved.getStatus(), null,
            "customer vehicle photo upload");
        return toVehicleEvidenceResponse(order, saved);
    }

    public StoreWorkbenchModels.VehicleEvidenceResponse getCustomerVehicleEvidence(MallOrder order) {
        return toVehicleEvidenceResponse(order, evidenceMapper.findLatest(order.getOrderId()));
    }

    private StoreWorkbenchModels.VehicleEvidenceResponse toVehicleEvidenceResponse(MallOrder order,
                                                                                   StoreEvidence evidence) {
        Map<String, String> images = evidence == null ? Map.of() : images(evidence);
        List<String> missing = new ArrayList<>(properties.getRequiredImages());
        if (properties.isVinImageRequired()) {
            missing.add("VIN");
        }
        missing.removeIf(type -> StringUtils.isNotBlank(images.get(type)));
        StoreWorkbenchModels.VehicleEvidenceResponse response = new StoreWorkbenchModels.VehicleEvidenceResponse();
        response.setOrderNo(order.getOrderNo());
        response.setVersion(evidence == null ? 0 : evidence.getVersion());
        response.setImages(images);
        response.setMissingItems(missing);
        return response;
    }

    public StoreEvidence requireVersion(Long orderId, Integer version) {
        StoreEvidence evidence = evidenceMapper.selectOne(com.folypay.common.mybatis.core.query.QueryBuilder
            .lambda(StoreEvidence.class).eq(true, StoreEvidence::getOrderId, orderId)
            .eq(true, StoreEvidence::getVersion, version).build());
        if (evidence == null) {
            throw new ServiceException("交付证据版本不存在");
        }
        return evidence;
    }

    void lock(StoreEvidence evidence) {
        evidence.setStatus("LOCKED");
        evidence.setConfirmationTokenHash(null);
        evidenceMapper.updateById(evidence);
    }

    public StoreWorkbenchModels.PrecheckResponse precheck(String orderNo) {
        StoreSession session = accessService.require("store:delivery:create");
        MallOrder order = orderService.requireOrder(orderNo, session.storeId());
        StoreEvidence evidence = evidenceMapper.findLatest(order.getOrderId());
        boolean assisted = isAssisted(order);
        boolean fullAssisted = assisted && PayTypeEnum.FULL.getCode().equals(order.getPayType());
        List<String> missing = new ArrayList<>();
        List<String> blockers = new ArrayList<>();
        if (PayTypeEnum.FULL.getCode().equals(order.getPayType())) {
            if (!hasSuccessfulCollection(order)) {
                blockers.add("FULL_PAYMENT_NOT_CONFIRMED");
            }
        } else if (!fullAssisted) {
            if (!OrderStatusEnum.CREDIT_APPROVED.getCode().equals(order.getStatus())) {
                blockers.add("ORDER_NOT_CREDIT_APPROVED");
            }
            if (StringUtils.isBlank(order.getCreditContractNo())) {
                blockers.add("CREDIT_CONTRACT_NOT_SIGNED");
            }
            if (order.getDownPayment() == null || order.getDownPayment().signum() <= 0) {
                blockers.add("DOWN_PAYMENT_NOT_CONFIRMED");
            }
        }
        if (evidence == null) {
            missing.add("EVIDENCE_DRAFT");
        } else {
            if (StringUtils.isBlank(evidence.getVin())) {
                missing.add(assisted ? "VIN" : "VIN_MISMATCH");
            } else if (!evidence.getVin().matches("[A-HJ-NPR-Z0-9]{17}")) {
                missing.add("VIN_INVALID");
            } else if (!assisted && !evidence.getVin().equalsIgnoreCase(order.getVehicleVin())) {
                missing.add("VIN_MISMATCH");
            }
            Map<String, String> images = images(evidence);
            List<String> required = new ArrayList<>(properties.getRequiredImages());
            if (properties.isVinImageRequired()) required.add("VIN");
            required.stream().filter(type -> StringUtils.isBlank(images.get(type))).forEach(missing::add);
            if (missing.isEmpty()) {
                try {
                    validateVehicle(order, evidence);
                } catch (RuntimeException exception) {
                    missing.add("FOAL_VEHICLE_VERIFICATION_FAILED");
                }
            }
        }
        StoreWorkbenchModels.PrecheckResponse response = new StoreWorkbenchModels.PrecheckResponse();
        response.setCanDeliver(missing.isEmpty() && blockers.isEmpty());
        response.setMissingItems(missing);
        response.setBlockers(blockers);
        response.setEvidenceVersion(evidence == null ? 0 : evidence.getVersion());
        if (response.isCanDeliver()) {
            String token = IdUtil.fastSimpleUUID() + IdUtil.fastSimpleUUID();
            evidence.setConfirmationTokenHash(DigestUtil.sha256Hex(token));
            evidenceMapper.updateById(evidence);
            response.setConfirmationToken(token);
        }
        return response;
    }

    /** 最终确认时再次执行与 precheck 相同的硬门禁，绕过页面不能直接交付。 */
    public void assertDeliverable(MallOrder order, StoreEvidence evidence) {
        boolean assisted = isAssisted(order);
        boolean fullAssisted = assisted && PayTypeEnum.FULL.getCode().equals(order.getPayType());
        if (!fullAssisted && (!OrderStatusEnum.CREDIT_APPROVED.getCode().equals(order.getStatus())
            || StringUtils.isBlank(order.getCreditContractNo()) || order.getDownPayment() == null
            || order.getDownPayment().signum() <= 0)) {
            throw new ServiceException("订单授信、合同或首付状态不满足交付条件");
        }
        if (fullAssisted && OrderStatusEnum.CANCELLED.getCode().equals(order.getStatus())) {
            throw new ServiceException("订单已取消，不能交付");
        }
        if (PayTypeEnum.FULL.getCode().equals(order.getPayType()) && !hasSuccessfulCollection(order)) {
            throw new ServiceException("全款尚未确认收款成功，不能交付");
        }
        Map<String, String> images = images(evidence);
        List<String> required = new ArrayList<>(properties.getRequiredImages());
        if (properties.isVinImageRequired()) required.add("VIN");
        boolean imagesComplete = required.stream().allMatch(type -> StringUtils.isNotBlank(images.get(type)));
        boolean vinInvalid = StringUtils.isBlank(evidence.getVin())
            || !evidence.getVin().matches("[A-HJ-NPR-Z0-9]{17}")
            || (!assisted && !evidence.getVin().equalsIgnoreCase(order.getVehicleVin()))
            || (assisted && StringUtils.isNotBlank(order.getVehicleVin())
                && !evidence.getVin().equalsIgnoreCase(order.getVehicleVin()));
        if (vinInvalid || !imagesComplete) {
            throw new ServiceException("车辆或必需影像不完整");
        }
        validateVehicle(order, evidence);
    }

    private boolean hasSuccessfulCollection(MallOrder order) {
        return collectionOrderMapper.selectCount(com.folypay.common.mybatis.core.query.QueryBuilder
            .lambda(com.folypay.mall.purchase.domain.MallCollectionOrder.class)
            .eq(true, com.folypay.mall.purchase.domain.MallCollectionOrder::getOrderId, order.getOrderId())
            .eq(true, com.folypay.mall.purchase.domain.MallCollectionOrder::getStatus, "SUCCESS")
            .build()) > 0;
    }

    private StoreEvidence save(MallOrder order, StoreWorkbenchModels.EvidenceRequest request, boolean correction) {
        if (request == null || request.getExpectedVersion() == null || !hasChanges(request)) {
            throw new ServiceException("证据版本不能为空，且空白草稿不能覆盖服务端内容");
        }
        StoreEvidence current = evidenceMapper.findLatest(order.getOrderId());
        int currentVersion = current == null ? 0 : current.getVersion();
        if (request.getExpectedVersion() != currentVersion) {
            throw new ServiceException("证据已被其他页面更新，请刷新后重试");
        }
        boolean locked = current != null && ("LOCKED".equals(current.getStatus())
            || "CORRECTION".equals(current.getStatus()));
        if (locked && (!correction || StringUtils.isBlank(request.getCorrectionReason()))) {
            throw new ServiceException("已交付证据只能通过补正原因追加版本");
        }
        if (!locked && correction) {
            throw new ServiceException("当前证据无需补正");
        }
        StoreEvidence next = new StoreEvidence();
        next.setEvidenceId(IdWorker.getId());
        next.setOrderId(order.getOrderId());
        next.setVersion(currentVersion + 1);
        next.setPreviousVersion(currentVersion == 0 ? null : currentVersion);
        next.setStatus(locked ? "CORRECTION" : "DRAFT");
        boolean assisted = isAssisted(order);
        next.setVin(choose(request.getVin(), current == null ? null : current.getVin()));
        if (next.getVin() != null) next.setVin(next.getVin().toUpperCase());
        if (StringUtils.isNotBlank(next.getVin())) {
            if (!next.getVin().matches("[A-HJ-NPR-Z0-9]{17}")) {
                throw new ServiceException("VIN必须为17位有效车辆识别码");
            }
            if (!assisted && !next.getVin().equalsIgnoreCase(order.getVehicleVin())) {
                throw new ServiceException("VIN必须为17位且与订单车辆一致");
            }
            if (assisted && StringUtils.isNotBlank(order.getVehicleVin())
                && !next.getVin().equalsIgnoreCase(order.getVehicleVin())) {
                throw new ServiceException("VIN与订单已确认车辆不一致");
            }
        } else if (!assisted) {
            throw new ServiceException("VIN必须为17位且与订单车辆一致");
        }
        next.setEmergencyContactName(choose(request.getEmergencyContactName(),
            current == null ? null : current.getEmergencyContactName()));
        next.setEmergencyContactPhone(choose(request.getEmergencyContactPhone(),
            current == null ? null : current.getEmergencyContactPhone()));
        next.setEmergencyContactRelationship(choose(request.getEmergencyContactRelationship(),
            current == null ? null : current.getEmergencyContactRelationship()));
        next.setAuthorizationConfirmed(request.getAuthorizationConfirmed() != null ? request.getAuthorizationConfirmed()
            : current != null && Boolean.TRUE.equals(current.getAuthorizationConfirmed()));
        Map<String, String> merged = current == null ? new LinkedHashMap<>() : new LinkedHashMap<>(images(current));
        if (request.getImages() != null) {
            request.getImages().forEach((type, ref) -> {
                if (!IMAGE_TYPES.contains(type) || StringUtils.isBlank(ref)) return;
                String prefix = "oss://store/evidence/" + order.getOrderNo() + "/" + type + "/";
                if (!ref.startsWith(prefix) || !ref.matches("oss://store/evidence/[A-Za-z0-9_-]+/[A-Z]+/[0-9a-f]{32}\\.enc")) {
                    throw new ServiceException("影像不属于当前订单或证据类型受控存储区");
                }
                merged.put(type, ref);
            });
        }
        next.setImagesJson(jsonMapper.writeValueAsString(merged));
        next.setCorrectionReason(correction ? request.getCorrectionReason() : null);
        next.setCreateTime(MallTime.now());
        evidenceMapper.insert(next);
        return next;
    }

    private boolean hasChanges(StoreWorkbenchModels.EvidenceRequest request) {
        return StringUtils.isNotBlank(request.getVin()) || StringUtils.isNotBlank(request.getEmergencyContactName())
            || StringUtils.isNotBlank(request.getEmergencyContactPhone())
            || StringUtils.isNotBlank(request.getEmergencyContactRelationship())
            || request.getAuthorizationConfirmed() != null
            || request.getImages() != null && request.getImages().values().stream().anyMatch(StringUtils::isNotBlank);
    }

    private StoreWorkbenchModels.EvidenceResponse toResponse(MallOrder order, StoreEvidence evidence) {
        StoreWorkbenchModels.EvidenceResponse response = new StoreWorkbenchModels.EvidenceResponse();
        response.setOrderNo(order.getOrderNo());
        response.setVersion(evidence == null ? 0 : evidence.getVersion());
        response.setPreviousVersion(evidence == null ? null : evidence.getPreviousVersion());
        response.setStatus(evidence == null ? "DRAFT" : evidence.getStatus());
        response.setVin(evidence == null ? null : evidence.getVin());
        response.setEmergencyContactName(evidence == null ? null : evidence.getEmergencyContactName());
        response.setEmergencyContactPhone(evidence == null ? null : evidence.getEmergencyContactPhone());
        response.setEmergencyContactRelationship(evidence == null ? null : evidence.getEmergencyContactRelationship());
        response.setAuthorizationConfirmed(evidence != null && Boolean.TRUE.equals(evidence.getAuthorizationConfirmed()));
        response.setImages(evidence == null ? Map.of() : images(evidence));
        response.setCorrectionReason(evidence == null ? null : evidence.getCorrectionReason());
        return response;
    }

    private Map<String, String> images(StoreEvidence evidence) {
        if (StringUtils.isBlank(evidence.getImagesJson())) return Map.of();
        Map<String, String> value = jsonMapper.readValue(evidence.getImagesJson(), new TypeReference<>() { });
        return value == null ? Map.of() : value;
    }

    private String choose(String incoming, String existing) {
        return StringUtils.isNotBlank(incoming) ? incoming.trim() : existing;
    }

    private boolean isAssisted(MallOrder order) {
        return order != null && "STORE_ASSISTED".equals(order.getSource());
    }

    private void validateVehicle(MallOrder order, StoreEvidence evidence) {
        if (!"FOAL".equals(order.getSource())) return;
        StoreChannelAdapter adapter = channelAdapters.stream().filter(item -> "FOAL".equals(item.channel()))
            .findFirst().orElseThrow(() -> new ServiceException("FOAL渠道适配未启用"));
        if (!adapter.validateVehicle(order.getOrderNo(), evidence.getVin())) {
            throw new ServiceException("FOAL 车辆信息与订单不匹配");
        }
    }
}

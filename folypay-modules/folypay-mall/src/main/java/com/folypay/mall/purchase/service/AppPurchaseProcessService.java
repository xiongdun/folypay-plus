package com.folypay.mall.purchase.service;

import cn.hutool.core.util.IdUtil;
import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.mall.config.properties.MallPurchaseProperties;
import com.folypay.mall.domain.MallGoods;
import com.folypay.mall.domain.MallStore;
import com.folypay.mall.enums.EnableStatusEnum;
import com.folypay.mall.enums.GoodsStatusEnum;
import com.folypay.mall.mapper.MallGoodsMapper;
import com.folypay.mall.mapper.MallStoreMapper;
import com.folypay.mall.purchase.domain.MallPurchaseProcess;
import com.folypay.mall.purchase.domain.MallPurchaseProcessEvent;
import com.folypay.mall.purchase.domain.MallVisitPass;
import com.folypay.mall.purchase.domain.bo.PurchaseProcessCreateBo;
import com.folypay.mall.purchase.domain.bo.PurchaseTargetUpdateBo;
import com.folypay.mall.purchase.domain.vo.PurchaseProcessVo;
import com.folypay.mall.purchase.domain.vo.VisitPassVo;
import com.folypay.mall.purchase.enums.ArrivalMethodEnum;
import com.folypay.mall.purchase.enums.PurchaseEntryTypeEnum;
import com.folypay.mall.purchase.enums.PurchaseLifecycleStatusEnum;
import com.folypay.mall.purchase.enums.PurchaseStageEnum;
import com.folypay.mall.purchase.enums.VisitPassStatusEnum;
import com.folypay.mall.purchase.mapper.MallPurchaseProcessEventMapper;
import com.folypay.mall.purchase.mapper.MallPurchaseProcessMapper;
import com.folypay.mall.purchase.mapper.MallVisitPassMapper;
import com.baomidou.lock.annotation.Lock4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;

/**
 * 客户侧销售流程建单、目标修改与一次性到店凭证。
 * 此服务只改变销售流程事实，不占用库存、价格或任何金融资源。
 */
@Service
@RequiredArgsConstructor
public class AppPurchaseProcessService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final List<String> INTENDED_PAY_TYPES = List.of("FULL", "INSTALLMENT");

    private final MallPurchaseProperties properties;
    private final MallPurchaseProcessMapper processMapper;
    private final MallVisitPassMapper passMapper;
    private final MallPurchaseProcessEventMapper eventMapper;
    private final MallStoreMapper storeMapper;
    private final MallGoodsMapper goodsMapper;

    /**
     * 按客户和请求号幂等创建流程；普通浏览不调用此入口。
     */
    @Lock4j(keys = {"#bo.requestId"})
    @Transactional(rollbackFor = Exception.class)
    public PurchaseProcessVo create(PurchaseProcessCreateBo bo) {
        requireEnabled();
        Long customerId = currentUserId();
        PurchaseEntryTypeEnum entry = PurchaseEntryTypeEnum.of(bo.getEntryType());
        if (entry == null) {
            throw new ServiceException("不支持的流程入口");
        }
        String intendedPayType = normalizePayType(bo.getIntendedPayType());
        validateTarget(bo.getTargetStoreId(), bo.getTargetGoodsId());
        String requestHash = requestHash(entry.getCode(), bo.getTargetStoreId(), bo.getTargetGoodsId(), intendedPayType);
        MallPurchaseProcess existing = processMapper.lambda()
            .eq(MallPurchaseProcess::getCustomerUserId, customerId)
            .eq(MallPurchaseProcess::getCreateRequestId, bo.getRequestId()).one();
        if (existing != null) {
            if (!requestHash.equals(existing.getCreateRequestHash())) {
                throw new ServiceException("相同建单请求号不能提交不同内容");
            }
            return toVo(existing);
        }
        LocalDateTime now = LocalDateTime.now();
        MallPurchaseProcess process = new MallPurchaseProcess();
        process.setProcessId(IdWorker.getId());
        process.setProcessNo("PP" + process.getProcessId());
        process.setCustomerUserId(customerId);
        process.setEntryType(entry.getCode());
        process.setSourceChannel("H5");
        process.setTargetStoreId(bo.getTargetStoreId());
        process.setTargetGoodsId(bo.getTargetGoodsId());
        process.setIntendedPayType(intendedPayType);
        process.setCreateRequestId(bo.getRequestId());
        process.setCreateRequestHash(requestHash);
        process.setLifecycleStatus(PurchaseLifecycleStatusEnum.ACTIVE.getCode());
        process.setCurrentStage(PurchaseStageEnum.INTENT.getCode());
        process.setVersion(0);
        process.setDelFlag("0");
        process.setCreateTime(now);
        processMapper.insert(process);
        event(process, "PROCESS_CREATED:" + bo.getRequestId(), "PROCESS_CREATED",
            null, process.getCurrentStage(), null, process.getLifecycleStatus(),
            "CUSTOMER", customerId, "REQUEST", bo.getRequestId(), now);
        return toVo(process);
    }

    /**
     * 查询本人流程；不存在与无权访问返回同一结果。
     */
    public PurchaseProcessVo getMine(String processNo) {
        return toVo(requireOwned(processNo));
    }

    /**
     * 到店前修改目标和意向商品，同时使旧到店凭证失效。
     */
    @Lock4j(keys = {"#processNo"})
    @Transactional(rollbackFor = Exception.class)
    public PurchaseProcessVo changeTarget(String processNo, PurchaseTargetUpdateBo bo) {
        requireEnabled();
        Long customerId = currentUserId();
        MallPurchaseProcess process = requireOwned(processNo);
        if (!PurchaseLifecycleStatusEnum.ACTIVE.getCode().equals(process.getLifecycleStatus())
            || !PurchaseStageEnum.INTENT.getCode().equals(process.getCurrentStage())) {
            throw new ServiceException("到店后不能修改意向目标");
        }
        validateTarget(bo.getTargetStoreId(), bo.getTargetGoodsId());
        String eventKey = "TARGET_CHANGED:" + bo.getRequestId();
        MallPurchaseProcessEvent previous = eventMapper.lambda()
            .eq(MallPurchaseProcessEvent::getProcessId, process.getProcessId())
            .eq(MallPurchaseProcessEvent::getEventKey, eventKey).one();
        String contentHash = requestHash(process.getEntryType(), bo.getTargetStoreId(), bo.getTargetGoodsId(),
            process.getIntendedPayType());
        if (previous != null) {
            if (!contentHash.equals(previous.getEvidenceId())) {
                throw new ServiceException("相同修改请求号不能提交不同内容");
            }
            return toVo(processMapper.selectById(process.getProcessId()));
        }
        String fromStage = process.getCurrentStage();
        process.setTargetStoreId(bo.getTargetStoreId());
        process.setTargetGoodsId(bo.getTargetGoodsId());
        process.setUpdateTime(LocalDateTime.now());
        if (processMapper.updateById(process) != 1) {
            throw new ServiceException("流程已变化，请刷新后重试");
        }
        passMapper.update(null, Wrappers.<MallVisitPass>lambdaUpdate()
            .set(MallVisitPass::getStatus, VisitPassStatusEnum.SUPERSEDED.getCode())
            .setSql("version = version + 1")
            .eq(MallVisitPass::getProcessId, process.getProcessId())
            .eq(MallVisitPass::getStatus, VisitPassStatusEnum.ACTIVE.getCode()));
        event(process, eventKey, "TARGET_CHANGED", fromStage, process.getCurrentStage(),
            process.getLifecycleStatus(), process.getLifecycleStatus(), "CUSTOMER", customerId,
            "CONTENT_HASH", contentHash, LocalDateTime.now());
        return toVo(process);
    }

    /**
     * 为本人意向流程生成或替换一次性到店凭证，明文仅在本响应返回。
     */
    @Lock4j(keys = {"#processNo"})
    @Transactional(rollbackFor = Exception.class)
    public VisitPassVo generateVisitPass(String processNo) {
        requireEnabled();
        MallPurchaseProcess process = requireOwned(processNo);
        if (!PurchaseLifecycleStatusEnum.ACTIVE.getCode().equals(process.getLifecycleStatus())
            || !PurchaseStageEnum.INTENT.getCode().equals(process.getCurrentStage())) {
            throw new ServiceException("当前流程不能生成到店凭证");
        }
        LocalDateTime now = LocalDateTime.now();
        String raw = newPassCode();
        String hash = DigestUtil.sha256Hex(raw);
        LocalDateTime expiresAt = now.plus(properties.getVisitPassTtl());
        MallVisitPass pass = passMapper.lambda().eq(MallVisitPass::getProcessId, process.getProcessId()).one();
        int generation;
        if (pass == null) {
            generation = 1;
            pass = new MallVisitPass();
            pass.setPassId(IdWorker.getId());
            pass.setProcessId(process.getProcessId());
            pass.setCustomerUserId(process.getCustomerUserId());
            pass.setStoreId(process.getTargetStoreId());
            pass.setPassHash(hash);
            pass.setGeneration(generation);
            pass.setStatus(VisitPassStatusEnum.ACTIVE.getCode());
            pass.setExpiresAt(expiresAt);
            pass.setVersion(0);
            pass.setDelFlag("0");
            pass.setCreateTime(now);
            passMapper.insert(pass);
        } else {
            if (VisitPassStatusEnum.CONSUMED.getCode().equals(pass.getStatus())) {
                throw new ServiceException("到店凭证已核验，不能再次生成");
            }
            generation = pass.getGeneration() + 1;
            pass.setStoreId(process.getTargetStoreId());
            pass.setPassHash(hash);
            pass.setGeneration(generation);
            pass.setStatus(VisitPassStatusEnum.ACTIVE.getCode());
            pass.setExpiresAt(expiresAt);
            pass.setConsumedAt(null);
            pass.setConsumedByEmployeeId(null);
            pass.setUpdateTime(now);
            if (passMapper.updateById(pass) != 1) {
                throw new ServiceException("到店凭证已变化，请重试");
            }
        }
        event(process, "PASS_GENERATED:" + generation, "VISIT_PASS_GENERATED",
            process.getCurrentStage(), process.getCurrentStage(), process.getLifecycleStatus(),
            process.getLifecycleStatus(), "CUSTOMER", currentUserId(), "PASS", String.valueOf(pass.getPassId()), now);
        VisitPassVo vo = new VisitPassVo();
        vo.setProcessNo(process.getProcessNo());
        vo.setPassCode(raw);
        vo.setExpiresAt(expiresAt);
        vo.setGeneration(generation);
        return vo;
    }

    MallPurchaseProcess requireOwned(String processNo) {
        if (StringUtils.isBlank(processNo)) {
            throw new ServiceException("流程不存在");
        }
        MallPurchaseProcess process = processMapper.lambda()
            .eq(MallPurchaseProcess::getProcessNo, processNo).one();
        if (process == null || !currentUserId().equals(process.getCustomerUserId())) {
            throw new ServiceException("流程不存在");
        }
        return process;
    }

    private void validateTarget(Long storeId, Long goodsId) {
        MallStore store = storeId == null ? null : storeMapper.selectById(storeId);
        if (store == null || !EnableStatusEnum.ENABLE.getCode().equals(store.getStatus())
            || !"1".equals(store.getSupportPickup())) {
            throw new ServiceException("目标门店不可到店选购");
        }
        MallGoods goods = goodsId == null ? null : goodsMapper.selectById(goodsId);
        if (goods == null || !GoodsStatusEnum.ON_SHELF.getCode().equals(goods.getStatus())) {
            throw new ServiceException("意向商品不可购买");
        }
    }

    private String normalizePayType(String value) {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        String normalized = value.trim().toUpperCase(java.util.Locale.ROOT);
        if (!INTENDED_PAY_TYPES.contains(normalized)) {
            throw new ServiceException("意向付款方式不合法");
        }
        return normalized;
    }

    private String requestHash(String entry, Long storeId, Long goodsId, String payType) {
        return DigestUtil.sha256Hex(String.join("|", entry, String.valueOf(storeId), String.valueOf(goodsId),
            StringUtils.blankToDefault(payType, "")));
    }

    private String newPassCode() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private void event(MallPurchaseProcess process, String eventKey, String eventType,
                       String fromStage, String toStage, String fromStatus, String toStatus,
                       String actorType, Long actorId, String evidenceType, String evidenceId,
                       LocalDateTime occurredAt) {
        MallPurchaseProcessEvent event = new MallPurchaseProcessEvent();
        event.setEventId(IdWorker.getId());
        event.setProcessId(process.getProcessId());
        event.setEventKey(eventKey);
        event.setEventType(eventType);
        event.setFromStage(fromStage);
        event.setToStage(toStage);
        event.setFromStatus(fromStatus);
        event.setToStatus(toStatus);
        event.setActorType(actorType);
        event.setActorId(actorId);
        event.setEvidenceType(evidenceType);
        event.setEvidenceId(evidenceId);
        event.setOccurredAt(occurredAt);
        event.setCreateTime(occurredAt);
        eventMapper.insert(event);
    }

    private void requireEnabled() {
        if (!properties.isEnabled()) {
            throw new ServiceException("线上线下成交流程暂未开放");
        }
    }

    Long currentUserId() {
        return LoginHelper.getUserId();
    }

    private PurchaseProcessVo toVo(MallPurchaseProcess source) {
        PurchaseProcessVo vo = new PurchaseProcessVo();
        vo.setProcessId(source.getProcessId());
        vo.setProcessNo(source.getProcessNo());
        vo.setCustomerUserId(source.getCustomerUserId());
        vo.setEntryType(source.getEntryType());
        vo.setTargetStoreId(source.getTargetStoreId());
        vo.setTargetGoodsId(source.getTargetGoodsId());
        vo.setIntendedPayType(source.getIntendedPayType());
        vo.setLifecycleStatus(source.getLifecycleStatus());
        vo.setCurrentStage(source.getCurrentStage());
        vo.setVisitId(source.getVisitId());
        vo.setArrivedStoreId(source.getArrivedStoreId());
        vo.setArrivedAt(source.getArrivedAt());
        vo.setArrivalMethod(source.getArrivalMethod());
        vo.setCurrentEmployeeId(source.getCurrentEmployeeId());
        vo.setExceptionCode(source.getExceptionCode());
        vo.setClosedReason(source.getClosedReason());
        vo.setWonOrderId(source.getWonOrderId());
        vo.setVersion(source.getVersion());
        vo.setCreateTime(source.getCreateTime());
        return vo;
    }
}

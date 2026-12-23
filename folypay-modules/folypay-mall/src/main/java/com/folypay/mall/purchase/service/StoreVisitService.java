package com.folypay.mall.purchase.service;

import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.mall.config.properties.MallPurchaseProperties;
import com.folypay.mall.purchase.domain.MallPurchaseProcess;
import com.folypay.mall.purchase.domain.MallPurchaseProcessEvent;
import com.folypay.mall.purchase.domain.MallStoreVisit;
import com.folypay.mall.purchase.domain.MallVisitPass;
import com.folypay.mall.purchase.domain.bo.StoreVisitVerifyBo;
import com.folypay.mall.purchase.domain.vo.StoreVisitVo;
import com.folypay.mall.purchase.enums.ArrivalMethodEnum;
import com.folypay.mall.purchase.enums.PurchaseLifecycleStatusEnum;
import com.folypay.mall.purchase.enums.PurchaseStageEnum;
import com.folypay.mall.purchase.enums.VisitPassStatusEnum;
import com.folypay.mall.purchase.mapper.MallPurchaseProcessEventMapper;
import com.folypay.mall.purchase.mapper.MallPurchaseProcessMapper;
import com.folypay.mall.purchase.mapper.MallStoreVisitMapper;
import com.folypay.mall.purchase.mapper.MallVisitPassMapper;
import com.folypay.mall.store.service.StoreAccessService;
import com.folypay.mall.store.service.StoreSession;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import com.folypay.mall.core.MallTime;

/**
 * 门店员工核验到店凭证。第一版只允许 STAFF_CODE。
 */
@Service
@RequiredArgsConstructor
public class StoreVisitService {

    private final MallPurchaseProperties properties;
    private final StoreAccessService accessService;
    private final MallPurchaseProcessMapper processMapper;
    private final MallVisitPassMapper passMapper;
    private final MallStoreVisitMapper visitMapper;
    private final MallPurchaseProcessEventMapper eventMapper;

    /**
     * 核验客户出示的一次性到店码，原子消费并形成到店事实。
     */
    @Transactional(rollbackFor = Exception.class)
    public StoreVisitVo verify(String processNo, StoreVisitVerifyBo bo) {
        if (!properties.isEnabled()) {
            throw new ServiceException("线上线下成交流程暂未开放");
        }
        if (!properties.getEnabledArrivalMethods().contains(ArrivalMethodEnum.STAFF_CODE.getCode())) {
            throw new ServiceException("员工核验到店方式暂未开放");
        }
        StoreSession session = accessService.require("store:visit:verify");
        LocalDateTime now = LocalDateTime.now();
        String hash = DigestUtil.sha256Hex(bo.getPassCode().trim());
        MallVisitPass pass = passMapper.lambda().eq(MallVisitPass::getPassHash, hash).one();
        if (pass == null) {
            throw new ServiceException("到店凭证无效");
        }
        MallPurchaseProcess process = processMapper.selectById(pass.getProcessId());
        if (process == null || !process.getProcessNo().equals(processNo)
            || !process.getCustomerUserId().equals(pass.getCustomerUserId())
            || !session.storeId().equals(pass.getStoreId())
            || !session.storeId().equals(process.getTargetStoreId())) {
            throw new ServiceException("到店凭证无效或不属于当前门店");
        }
        StoreVisitVo duplicated = existingSuccess(pass, session, bo.getRequestId());
        if (duplicated != null) {
            return duplicated;
        }
        if (!VisitPassStatusEnum.ACTIVE.getCode().equals(pass.getStatus())
            || pass.getExpiresAt() == null || !pass.getExpiresAt().isAfter(now)) {
            throw new ServiceException("到店凭证已过期或失效");
        }
        int consumed = passMapper.update(null, Wrappers.<MallVisitPass>lambdaUpdate()
            .set(MallVisitPass::getStatus, VisitPassStatusEnum.CONSUMED.getCode())
            .set(MallVisitPass::getConsumedAt, now)
            .set(MallVisitPass::getConsumedByEmployeeId, session.employeeId())
            .setSql("version = version + 1")
            .eq(MallVisitPass::getPassId, pass.getPassId())
            .eq(MallVisitPass::getStatus, VisitPassStatusEnum.ACTIVE.getCode())
            .eq(MallVisitPass::getGeneration, pass.getGeneration())
            .eq(MallVisitPass::getStoreId, session.storeId())
            .gt(MallVisitPass::getExpiresAt, now));
        if (consumed != 1) {
            pass = passMapper.selectById(pass.getPassId());
            duplicated = existingSuccess(pass, session, bo.getRequestId());
            if (duplicated != null) {
                return duplicated;
            }
            throw new ServiceException("到店凭证已使用或已失效");
        }
        MallStoreVisit visit = new MallStoreVisit();
        visit.setVisitId(IdWorker.getId());
        visit.setProcessId(process.getProcessId());
        visit.setCustomerUserId(process.getCustomerUserId());
        visit.setStoreId(session.storeId());
        visit.setEmployeeId(session.employeeId());
        visit.setPassId(pass.getPassId());
        visit.setArrivalMethod(ArrivalMethodEnum.STAFF_CODE.getCode());
        visit.setVerifyRequestId(bo.getRequestId());
        visit.setArrivedAt(now);
        visit.setDelFlag("0");
        visit.setCreateTime(now);
        visitMapper.insert(visit);
        int moved = processMapper.update(null, Wrappers.<MallPurchaseProcess>lambdaUpdate()
            .set(MallPurchaseProcess::getCurrentStage, PurchaseStageEnum.AT_STORE.getCode())
            .set(MallPurchaseProcess::getVisitId, visit.getVisitId())
            .set(MallPurchaseProcess::getArrivedStoreId, session.storeId())
            .set(MallPurchaseProcess::getArrivedAt, now)
            .set(MallPurchaseProcess::getArrivalMethod, ArrivalMethodEnum.STAFF_CODE.getCode())
            .set(MallPurchaseProcess::getVerifiedByEmployeeId, session.employeeId())
            .set(MallPurchaseProcess::getCurrentEmployeeId, session.employeeId())
            .set(MallPurchaseProcess::getUpdateTime, now)
            .setSql("version = version + 1")
            .eq(MallPurchaseProcess::getProcessId, process.getProcessId())
            .eq(MallPurchaseProcess::getLifecycleStatus, PurchaseLifecycleStatusEnum.ACTIVE.getCode())
            .eq(MallPurchaseProcess::getCurrentStage, PurchaseStageEnum.INTENT.getCode())
            .eq(MallPurchaseProcess::getTargetStoreId, session.storeId())
            .eq(MallPurchaseProcess::getVersion, process.getVersion()));
        if (moved != 1) {
            throw new ServiceException("流程已变化，请刷新后重试");
        }
        MallPurchaseProcessEvent event = new MallPurchaseProcessEvent();
        event.setEventId(IdWorker.getId());
        event.setProcessId(process.getProcessId());
        event.setEventKey("VISIT_VERIFIED:" + visit.getVisitId());
        event.setEventType("VISIT_VERIFIED");
        event.setFromStage(PurchaseStageEnum.INTENT.getCode());
        event.setToStage(PurchaseStageEnum.AT_STORE.getCode());
        event.setFromStatus(PurchaseLifecycleStatusEnum.ACTIVE.getCode());
        event.setToStatus(PurchaseLifecycleStatusEnum.ACTIVE.getCode());
        event.setActorType("EMPLOYEE");
        event.setActorId(session.employeeId());
        event.setEvidenceType("STORE_VISIT");
        event.setEvidenceId(String.valueOf(visit.getVisitId()));
        event.setOccurredAt(now);
        event.setCreateTime(now);
        eventMapper.insert(event);
        return toVo(visit, process.getProcessNo());
    }

    private StoreVisitVo existingSuccess(MallVisitPass pass, StoreSession session, String requestId) {
        if (!VisitPassStatusEnum.CONSUMED.getCode().equals(pass.getStatus())) {
            return null;
        }
        MallStoreVisit visit = visitMapper.lambda().eq(MallStoreVisit::getPassId, pass.getPassId()).one();
        if (visit == null) {
            return null;
        }
        if (visit.getEmployeeId().equals(session.employeeId()) && visit.getStoreId().equals(session.storeId())
            && visit.getVerifyRequestId().equals(requestId)) {
            MallPurchaseProcess process = processMapper.selectById(pass.getProcessId());
            return toVo(visit, process.getProcessNo());
        }
        return null;
    }

    /**
     * 同门店另一名已授权员工接手已到店流程；只改经办员工，不改客户、到店事实或订单。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long takeOver(String processNo, String requestId) {
        if (!properties.isEnabled()) {
            throw new ServiceException("线上线下成交流程暂未开放");
        }
        StoreSession session = accessService.require("store:order:create");
        MallPurchaseProcess process = processMapper.lambda().eq(MallPurchaseProcess::getProcessNo, processNo).one();
        if (process == null || !PurchaseLifecycleStatusEnum.ACTIVE.getCode().equals(process.getLifecycleStatus())
            || process.getVisitId() == null || !session.storeId().equals(process.getArrivedStoreId())
            || !List.of(PurchaseStageEnum.AT_STORE.getCode(), PurchaseStageEnum.IN_TRADE.getCode())
                .contains(process.getCurrentStage())) {
            throw new ServiceException("当前门店没有可接手的已到店流程");
        }
        if (session.employeeId().equals(process.getCurrentEmployeeId())) {
            return session.employeeId();
        }
        LocalDateTime now = MallTime.now();
        int updated = processMapper.update(null, Wrappers.<MallPurchaseProcess>lambdaUpdate()
            .set(MallPurchaseProcess::getCurrentEmployeeId, session.employeeId())
            .set(MallPurchaseProcess::getUpdateTime, now)
            .setSql("version = version + 1")
            .eq(MallPurchaseProcess::getProcessId, process.getProcessId())
            .eq(MallPurchaseProcess::getVersion, process.getVersion())
            .eq(MallPurchaseProcess::getLifecycleStatus, PurchaseLifecycleStatusEnum.ACTIVE.getCode()));
        if (updated != 1) {
            throw new ServiceException("流程状态已变化，请刷新后重试");
        }
        MallPurchaseProcessEvent event = new MallPurchaseProcessEvent();
        event.setEventId(IdWorker.getId());
        event.setProcessId(process.getProcessId());
        event.setEventKey("STAFF_HANDOVER:" + requestId);
        event.setEventType("STAFF_HANDOVER");
        event.setFromStage(process.getCurrentStage());
        event.setToStage(process.getCurrentStage());
        event.setFromStatus(PurchaseLifecycleStatusEnum.ACTIVE.getCode());
        event.setToStatus(PurchaseLifecycleStatusEnum.ACTIVE.getCode());
        event.setActorType("EMPLOYEE");
        event.setActorId(session.employeeId());
        event.setEvidenceType("STAFF_HANDOVER");
        event.setEvidenceId(requestId);
        event.setOccurredAt(now);
        event.setCreateTime(now);
        eventMapper.insert(event);
        return session.employeeId();
    }

    private StoreVisitVo toVo(MallStoreVisit visit, String processNo) {
        StoreVisitVo vo = new StoreVisitVo();
        vo.setVisitId(visit.getVisitId());
        vo.setProcessNo(processNo);
        vo.setCustomerUserId(visit.getCustomerUserId());
        vo.setStoreId(visit.getStoreId());
        vo.setEmployeeId(visit.getEmployeeId());
        vo.setArrivalMethod(visit.getArrivalMethod());
        vo.setRequestId(visit.getVerifyRequestId());
        vo.setArrivedAt(visit.getArrivedAt());
        return vo;
    }
}

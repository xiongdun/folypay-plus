package com.folypay.mall.store.service;

import cn.hutool.core.util.IdUtil;
import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.lock.annotation.Lock4j;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.mall.api.domain.store.RemoteStoreUploadSessionVo;
import com.folypay.mall.core.MallTime;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.MallStore;
import com.folypay.mall.enums.EnableStatusEnum;
import com.folypay.mall.mapper.MallStoreMapper;
import com.folypay.mall.store.domain.StoreUploadSession;
import com.folypay.mall.store.domain.StoreUploadTicket;
import com.folypay.mall.store.mapper.StoreUploadSessionMapper;
import com.folypay.mall.store.mapper.StoreUploadTicketMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Set;

/** 高熵一次性 ticket 与短会上传会话。 */
@Service
@RequiredArgsConstructor
public class StoreUploadService {
    static final String ACTIONS = "EVIDENCE_READ,EVIDENCE_WRITE,FILE_UPLOAD,FILE_READ";
    private final StoreAccessService accessService;
    private final StoreOrderService orderService;
    private final StoreUploadTicketMapper ticketMapper;
    private final StoreUploadSessionMapper sessionMapper;
    private final StoreWorkbenchProperties properties;
    private final MallStoreMapper storeMapper;
    private final StoreEvidenceService evidenceService;
    private final StoreAuditService auditService;

    @Transactional(rollbackFor = Exception.class)
    @Lock4j(keys = {"#orderNo"})
    public StoreWorkbenchModels.TicketResponse createTicket(String orderNo) {
        StoreSession session = accessService.require("store:evidence:edit");
        MallOrder order = orderService.requireOrder(orderNo, session.storeId());
        LocalDateTime now = MallTime.now();
        ticketMapper.supersedeOrderTickets(order.getOrderId(), now);
        sessionMapper.revokeOrderSessions(order.getOrderId(), now);
        StoreUploadTicket previous = ticketMapper.selectOne(QueryBuilder.lambda(StoreUploadTicket.class)
            .eq(true, StoreUploadTicket::getOrderId, order.getOrderId())
            .orderByDesc(StoreUploadTicket::getGeneration).build().last("limit 1"));
        int generation = previous == null ? 1 : previous.getGeneration() + 1;
        String rawTicket = IdUtil.fastSimpleUUID() + IdUtil.fastSimpleUUID() + IdUtil.fastSimpleUUID();
        StoreUploadTicket ticket = new StoreUploadTicket();
        ticket.setTicketId(IdWorker.getId());
        ticket.setOrderId(order.getOrderId());
        ticket.setStoreId(session.storeId());
        ticket.setTicketHash(DigestUtil.sha256Hex(rawTicket));
        ticket.setGeneration(generation);
        ticket.setStatus("NEW");
        ticket.setExpireAt(now.plus(properties.getTicketTtl()));
        ticket.setCreateTime(now);
        ticketMapper.insert(ticket);
        auditService.record(session, order.getOrderId(), null, "UPLOAD_TICKET_CREATE", null,
            null, "NEW", null, "generation=" + generation);
        StoreWorkbenchModels.TicketResponse response = new StoreWorkbenchModels.TicketResponse();
        response.setTicket(rawTicket);
        response.setExpiresAt(ticket.getExpireAt());
        response.setExpiresAtEpochMs(MallTime.toEpochMilli(ticket.getExpireAt()));
        response.setGeneration(generation);
        return response;
    }

    /** PC 轮询只读取 ticket 状态，不回传可兑换的原始 ticket。 */
    public StoreWorkbenchModels.TicketStatusResponse currentTicket(String orderNo) {
        StoreSession session = accessService.require("store:evidence:list");
        MallOrder order = orderService.requireOrder(orderNo, session.storeId());
        StoreUploadTicket ticket = ticketMapper.selectOne(QueryBuilder.lambda(StoreUploadTicket.class)
            .eq(true, StoreUploadTicket::getOrderId, order.getOrderId())
            .orderByDesc(StoreUploadTicket::getGeneration).build().last("limit 1"));
        StoreWorkbenchModels.TicketStatusResponse response = new StoreWorkbenchModels.TicketStatusResponse();
        if (ticket == null) {
            response.setStatus("NONE");
            response.setGeneration(0);
            return response;
        }
        String status = ticket.getStatus();
        if ("NEW".equals(status) && !ticket.getExpireAt().isAfter(MallTime.now())) status = "EXPIRED";
        if ("REDEEMED".equals(status)) status = "USED";
        if ("SUPERSEDED".equals(status)) status = "REVOKED";
        response.setStatus(status);
        response.setExpiresAt(ticket.getExpireAt());
        response.setExpiresAtEpochMs(MallTime.toEpochMilli(ticket.getExpireAt()));
        response.setGeneration(ticket.getGeneration());
        return response;
    }

    @Transactional(rollbackFor = Exception.class)
    @Lock4j(keys = {"#orderNo"})
    public void revokeTickets(String orderNo) {
        StoreSession session = accessService.require("store:evidence:edit");
        MallOrder order = orderService.requireOrder(orderNo, session.storeId());
        LocalDateTime now = MallTime.now();
        ticketMapper.supersedeOrderTickets(order.getOrderId(), now);
        sessionMapper.revokeOrderSessions(order.getOrderId(), now);
        auditService.record(session, order.getOrderId(), null, "UPLOAD_TICKET_REVOKE", null,
            null, "REVOKED", null, "active sessions revoked");
    }

    /** 数据库条件更新保证并发兑换只有一个事务成功。 */
    @Transactional(rollbackFor = Exception.class)
    public StoreWorkbenchModels.ExchangeResponse exchange(StoreWorkbenchModels.ExchangeRequest request) {
        if (request == null || StringUtils.isBlank(request.getTicket()) || request.getTicket().length() < 64) {
            throw new ServiceException("上传凭证无效，请重新扫码");
        }
        String ticketHash = DigestUtil.sha256Hex(request.getTicket());
        LocalDateTime now = MallTime.now();
        if (ticketMapper.consume(ticketHash, now) != 1) {
            throw new ServiceException("上传凭证已使用、过期或撤销，请重新扫码");
        }
        StoreUploadTicket ticket = ticketMapper.selectOne(QueryBuilder.lambda(StoreUploadTicket.class)
            .eq(true, StoreUploadTicket::getTicketHash, ticketHash).build());
        MallOrder order = orderService.requireOrder(ticket.getOrderId(), ticket.getStoreId());
        String rawSession = IdUtil.fastSimpleUUID() + IdUtil.fastSimpleUUID() + IdUtil.fastSimpleUUID();
        StoreUploadSession uploadSession = new StoreUploadSession();
        uploadSession.setSessionId(IdWorker.getId());
        uploadSession.setTicketId(ticket.getTicketId());
        uploadSession.setOrderId(order.getOrderId());
        uploadSession.setSessionHash(DigestUtil.sha256Hex(rawSession));
        uploadSession.setStatus("ACTIVE");
        uploadSession.setExpireAt(now.plus(properties.getUploadSessionTtl()));
        uploadSession.setActions(ACTIONS);
        uploadSession.setCreateTime(now);
        sessionMapper.insert(uploadSession);
        auditService.record(new StoreSession(null, order.getStoreId(), Set.of()), order.getOrderId(), null,
            "UPLOAD_TICKET_EXCHANGE", null, "REDEEMED", "ACTIVE", null, "ticketId=" + ticket.getTicketId());
        StoreWorkbenchModels.ExchangeResponse response = new StoreWorkbenchModels.ExchangeResponse();
        response.setUploadSession(rawSession);
        response.setExpiresAt(uploadSession.getExpireAt());
        response.setExpiresAtEpochMs(MallTime.toEpochMilli(uploadSession.getExpireAt()));
        response.setOrderNo(order.getOrderNo());
        response.setEvidence(evidenceService.publicEvidence(order));
        return response;
    }

    public RemoteStoreUploadSessionVo validate(String rawSession, String orderNo, String action) {
        RemoteStoreUploadSessionVo result = new RemoteStoreUploadSessionVo();
        result.setValid(false);
        if (StringUtils.isBlank(rawSession) || StringUtils.isBlank(orderNo) || StringUtils.isBlank(action)) {
            return result;
        }
        StoreUploadSession session = sessionMapper.selectOne(QueryBuilder.lambda(StoreUploadSession.class)
            .eq(true, StoreUploadSession::getSessionHash, DigestUtil.sha256Hex(rawSession)).build());
        if (session == null || session.getOrderId() == null || !"ACTIVE".equals(session.getStatus())
            || session.getExpireAt() == null || !session.getExpireAt().isAfter(MallTime.now())) {
            return result;
        }
        Long storeId = orderStoreId(session.getOrderId());
        MallStore store = storeId == null ? null : storeMapper.selectById(storeId);
        if (store == null || !EnableStatusEnum.ENABLE.getCode().equals(store.getStatus())) {
            return result;
        }
        MallOrder order = orderService.requireOrder(session.getOrderId(), storeId);
        if (!orderNo.equals(order.getOrderNo()) || !Set.of(session.getActions().split(",")).contains(action)) {
            return result;
        }
        result.setValid(true);
        result.setOrderId(order.getOrderId());
        result.setOrderNo(order.getOrderNo());
        result.setExpireAt(session.getExpireAt());
        result.setActions(Set.of(session.getActions().split(",")));
        return result;
    }

    public MallOrder requireUploadOrder(String rawSession, String orderNo, String action) {
        RemoteStoreUploadSessionVo validated = validate(rawSession, orderNo, action);
        if (!validated.isValid()) {
            throw new ServiceException("上传会话无效、过期或不具备该订单动作权限");
        }
        return orderService.requireOrder(validated.getOrderId(), orderStoreId(validated.getOrderId()));
    }

    private Long orderStoreId(Long orderId) {
        StoreUploadTicket ticket = ticketMapper.selectOne(QueryBuilder.lambda(StoreUploadTicket.class)
            .eq(true, StoreUploadTicket::getOrderId, orderId)
            .orderByDesc(StoreUploadTicket::getGeneration).build().last("limit 1"));
        if (ticket == null) {
            throw new ServiceException("上传会话订单不存在");
        }
        return ticket.getStoreId();
    }
}

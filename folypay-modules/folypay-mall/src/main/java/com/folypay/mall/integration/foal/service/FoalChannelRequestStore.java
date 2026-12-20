package com.folypay.mall.integration.foal.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.mall.integration.foal.domain.FoalChannelRequest;
import com.folypay.mall.integration.foal.mapper.FoalChannelRequestMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** 独立事务保存本地请求事实，使外部成功后的本地失败可由任务恢复。 */
@Service
@RequiredArgsConstructor
public class FoalChannelRequestStore {

    private final FoalChannelRequestMapper requestMapper;

    @Transactional(rollbackFor = Exception.class)
    public FoalChannelRequest begin(String operation, String requestId, String internalOrderNo,
                                    String externalOrderNo, String storeNo, String payload, String payloadHash) {
        FoalChannelRequest existing = find(operation, requestId);
        if (existing != null) {
            if (!existing.getPayloadHash().equals(payloadHash)) {
                throw new ServiceException("FOAL 请求号已用于不同报文:" + operation);
            }
            return existing;
        }
        LocalDateTime now = LocalDateTime.now();
        FoalChannelRequest request = new FoalChannelRequest();
        request.setRequestId(requestId);
        request.setOperation(operation);
        request.setInternalOrderNo(internalOrderNo);
        request.setExternalOrderNo(externalOrderNo);
        request.setStoreNo(storeNo);
        request.setRequestPayload(payload);
        request.setPayloadHash(payloadHash);
        request.setStatus("PENDING");
        request.setAttemptCount(0);
        request.setRecoveryStatus("NONE");
        request.setNextRetryTime(now);
        request.setVersion(0);
        try {
            requestMapper.insert(request);
            return request;
        } catch (DuplicateKeyException exception) {
            FoalChannelRequest concurrent = find(operation, requestId);
            if (concurrent == null || !concurrent.getPayloadHash().equals(payloadHash)) {
                throw exception;
            }
            return concurrent;
        }
    }

    public FoalChannelRequest find(String operation, String requestId) {
        return requestMapper.selectOne(Wrappers.<FoalChannelRequest>lambdaQuery()
            .eq(FoalChannelRequest::getOperation, operation)
            .eq(FoalChannelRequest::getRequestId, requestId)
            .last("limit 1"));
    }

    public FoalChannelRequest findCreateByInternalOrder(String internalOrderNo) {
        return requestMapper.selectOne(Wrappers.<FoalChannelRequest>lambdaQuery()
            .eq(FoalChannelRequest::getOperation, "CREATE_ORDER")
            .eq(FoalChannelRequest::getInternalOrderNo, internalOrderNo)
            .orderByDesc(FoalChannelRequest::getRequestPk)
            .last("limit 1"));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public FoalChannelRequest dispatched(Long requestPk) {
        FoalChannelRequest request = required(requestPk);
        request.setAttemptCount((request.getAttemptCount() == null ? 0 : request.getAttemptCount()) + 1);
        request.setTraceId(request.getOperation() + ":" + request.getRequestId());
        request.setStatus("PENDING");
        update(request);
        return request;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void complete(Long requestPk, String externalOrderNo, String customerNo,
                         Integer channelStatus, long costMs, boolean recovered) {
        FoalChannelRequest request = required(requestPk);
        if ("SUCCESS".equals(request.getStatus())) {
            if (externalOrderNo != null && !externalOrderNo.equals(request.getExternalOrderNo())) {
                throw new ServiceException("FOAL 同一请求返回了不同外部订单");
            }
            return;
        }
        request.setExternalOrderNo(externalOrderNo);
        request.setCustomerNo(customerNo);
        request.setChannelStatus(channelStatus);
        request.setStatus("SUCCESS");
        request.setCostMs(costMs);
        request.setErrorCategory(null);
        request.setRecoveryStatus(recovered ? "RECOVERED" : "CONFIRMED");
        request.setNextRetryTime(null);
        request.setEventTime(LocalDateTime.now());
        update(request);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void failed(Long requestPk, String category, long costMs) {
        FoalChannelRequest request = required(requestPk);
        if ("SUCCESS".equals(request.getStatus())) {
            return;
        }
        boolean unknown = "TIMEOUT".equals(category) || "TRANSPORT".equals(category)
            || "INVALID_RESPONSE".equals(category) || "DELIVERY_PENDING".equals(category)
            || "QUERY_PENDING".equals(category);
        request.setStatus(unknown ? "PENDING" : "REJECTED");
        request.setErrorCategory(category);
        request.setCostMs(costMs);
        request.setRecoveryStatus(unknown ? "QUERY_REQUIRED" : "MANUAL_REQUIRED");
        request.setNextRetryTime(unknown ? LocalDateTime.now().plusSeconds(5) : null);
        update(request);
    }

    public List<FoalChannelRequest> pending(int batchSize) {
        int limit = Math.max(1, Math.min(batchSize, 500));
        return requestMapper.selectList(Wrappers.<FoalChannelRequest>lambdaQuery()
            .in(FoalChannelRequest::getStatus, "PENDING", "RETRY")
            .and(wrapper -> wrapper.isNull(FoalChannelRequest::getNextRetryTime)
                .or().le(FoalChannelRequest::getNextRetryTime, LocalDateTime.now()))
            .orderByAsc(FoalChannelRequest::getRequestPk)
            .last("limit " + limit));
    }

    public List<FoalChannelRequest> successfulCreates(int batchSize) {
        return successfulCreates(batchSize, 0L);
    }

    /** 按主键游标扫描已成功建单请求，避免已有映射的前批记录饿死后续补偿。 */
    public List<FoalChannelRequest> successfulCreates(int batchSize, long afterRequestPk) {
        int limit = Math.max(1, Math.min(batchSize, 500));
        return requestMapper.selectList(Wrappers.<FoalChannelRequest>lambdaQuery()
            .eq(FoalChannelRequest::getOperation, "CREATE_ORDER")
            .eq(FoalChannelRequest::getStatus, "SUCCESS")
            .isNotNull(FoalChannelRequest::getExternalOrderNo)
            .gt(FoalChannelRequest::getRequestPk, afterRequestPk)
            .orderByAsc(FoalChannelRequest::getRequestPk)
            .last("limit " + limit));
    }

    private FoalChannelRequest required(Long requestPk) {
        FoalChannelRequest request = requestMapper.selectById(requestPk);
        if (request == null) {
            throw new ServiceException("FOAL 渠道请求不存在");
        }
        return request;
    }

    private void update(FoalChannelRequest request) {
        if (requestMapper.updateById(request) == 0) {
            throw new ServiceException("FOAL 渠道请求已被并发更新");
        }
    }
}

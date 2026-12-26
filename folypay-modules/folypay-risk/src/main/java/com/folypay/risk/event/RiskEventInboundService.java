package com.folypay.risk.event;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.domain.RiskBehaviorView;
import com.folypay.risk.domain.RiskEvent;
import com.folypay.risk.domain.bo.RiskEventBo;
import com.folypay.risk.mapper.RiskEventMapper;
import com.folypay.risk.service.IRiskEventService;
import com.folypay.risk.service.RiskInsiderMonitoringService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 单项事件接收事务：事件、行为视图、预警和处置任务一并提交。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RiskEventInboundService {

    private final IRiskEventService eventService;
    private final RiskEventMapper eventMapper;
    private final RiskBehaviorViewService behaviorViewService;
    private final RiskPostloanService postloanService;

    @Autowired(required = false)
    private RiskInsiderMonitoringService insiderMonitoringService;

    /** 以独立事务接收一项，避免批量中其他项目失败回滚本项。 */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public RiskEvent accept(RiskEventBo bo) {
        RiskEvent latest = eventMapper.selectOne(Wrappers.<RiskEvent>lambdaQuery()
            .eq(RiskEvent::getLoanContractId, bo.getLoanContractId())
            .orderByDesc(RiskEvent::getOccurredTime)
            .orderByDesc(RiskEvent::getEventRecordId)
            .last("limit 1"));
        if (latest != null && bo.getOccurredTime().isBefore(latest.getOccurredTime())) {
            bo.setLateFlag("Y");
            bo.setRecalcFlag("Y");
            bo.setRecalcReason("发生时间早于已处理事件:" + latest.getEventId());
        }
        bo.setProcessStatus("PROCESSING");
        RiskEvent event = eventService.insertByBo(bo);
        if (event == null) {
            throw new ServiceException("事件接收记录保存失败");
        }
        RiskBehaviorView behavior = behaviorViewService.recalculate(event);
        postloanService.evaluate(event, behavior);
        recordInsiderOutcome(event);
        event.setProcessStatus("SUCCESS");
        eventMapper.updateById(event);
        bo.setProcessStatus("SUCCESS");
        return event;
    }

    private void recordInsiderOutcome(RiskEvent event) {
        if (insiderMonitoringService == null) {
            return;
        }
        try {
            insiderMonitoringService.recordOutcome(event);
        } catch (RuntimeException exception) {
            log.warn("risk insider outcome recording skipped, eventId={}", event.getEventId());
        }
    }
}

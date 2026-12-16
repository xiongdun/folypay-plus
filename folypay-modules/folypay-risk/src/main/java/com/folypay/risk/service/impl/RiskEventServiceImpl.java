package com.folypay.risk.service.impl;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskEvent;
import com.folypay.risk.domain.bo.RiskEventBo;
import com.folypay.risk.domain.vo.RiskEventVo;
import com.folypay.risk.mapper.RiskEventMapper;
import com.folypay.risk.service.IRiskEventService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 风险事件持久化服务实现。
 */
@Service
@RequiredArgsConstructor
public class RiskEventServiceImpl extends ServiceImpl<RiskEventMapper, RiskEvent> implements IRiskEventService {

    private final RiskEventMapper eventMapper;

    @Override
    public RiskEvent queryByEventId(String eventId) {
        return eventMapper.selectOne(QueryBuilder.lambda(RiskEvent.class)
            .eq(RiskEvent::getEventId, eventId)
            .build());
    }

    @Override
    public RiskEvent insertByBo(RiskEventBo bo) {
        RiskEvent event = MapstructUtils.convert(bo, RiskEvent.class);
        boolean saved = eventMapper.insert(event) > 0;
        if (saved) {
            bo.setEventRecordId(event.getEventRecordId());
            return event;
        }
        return null;
    }
}

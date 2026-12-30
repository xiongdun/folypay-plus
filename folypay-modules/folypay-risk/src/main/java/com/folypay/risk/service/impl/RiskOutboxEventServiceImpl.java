package com.folypay.risk.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskOutboxEvent;
import com.folypay.risk.domain.bo.RiskOutboxEventBo;
import com.folypay.risk.domain.vo.RiskOutboxEventVo;
import com.folypay.risk.mapper.RiskOutboxEventMapper;
import com.folypay.risk.service.IRiskOutboxEventService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;

/**
 * 风险 Outbox 事件服务实现。
 */
@RequiredArgsConstructor
@Service
public class RiskOutboxEventServiceImpl extends ServiceImpl<RiskOutboxEventMapper, RiskOutboxEvent>
    implements IRiskOutboxEventService {

    private final RiskOutboxEventMapper outboxEventMapper;

    @Override
    public RiskOutboxEventVo queryById(Long outboxId) {
        return outboxEventMapper.selectVoById(outboxId);
    }

    @Override
    public PageResult<RiskOutboxEventVo> queryPageList(RiskOutboxEventBo bo, PageQuery pageQuery) {
        Page<RiskOutboxEventVo> result = outboxEventMapper.selectVoPage(pageQuery.build(), buildQueryWrapper(bo));
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    @Override
    public List<RiskOutboxEventVo> queryList(RiskOutboxEventBo bo) {
        return outboxEventMapper.selectVoList(buildQueryWrapper(bo));
    }

    private LambdaQueryWrapper<RiskOutboxEvent> buildQueryWrapper(RiskOutboxEventBo bo) {
        return QueryBuilder.lambda(RiskOutboxEvent.class)
            .eqIfText(RiskOutboxEvent::getEventId, bo.getEventId())
            .eqIfText(RiskOutboxEvent::getEventType, bo.getEventType())
            .eqIfText(RiskOutboxEvent::getPublishStatus, bo.getPublishStatus())
            .orderByDesc(RiskOutboxEvent::getOutboxId)
            .build();
    }

    @Override
    public Boolean insertByBo(RiskOutboxEventBo bo) {
        RiskOutboxEvent add = MapstructUtils.convert(bo, RiskOutboxEvent.class);
        validEntityBeforeSave(add);
        boolean saved = outboxEventMapper.insert(add) > 0;
        if (saved) {
            bo.setOutboxId(add.getOutboxId());
        }
        return saved;
    }

    @Override
    public Boolean updateByBo(RiskOutboxEventBo bo) {
        RiskOutboxEvent update = MapstructUtils.convert(bo, RiskOutboxEvent.class);
        validEntityBeforeSave(update);
        return outboxEventMapper.updateById(update) > 0;
    }

    private void validEntityBeforeSave(RiskOutboxEvent entity) {
        // 后续事件唯一约束与发布状态机校验在此扩展。
    }

    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        if (isValid) {
            // 后续事件留存策略校验在此扩展。
        }
        return outboxEventMapper.deleteByIds(ids) > 0;
    }
}

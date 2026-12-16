package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.risk.domain.RiskOutboxEvent;
import com.folypay.risk.domain.vo.RiskOutboxEventVo;

/**
 * 风险 Outbox 事件数据层。
 */
public interface RiskOutboxEventMapper extends BaseMapperPlus<RiskOutboxEvent, RiskOutboxEventVo> {
}

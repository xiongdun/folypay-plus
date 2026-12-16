package com.folypay.credit.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.CreditOutboxEvent;
import com.folypay.credit.domain.vo.CreditOutboxEventVo;

/**
 * 信贷风险决策 Outbox 数据层。
 *
 * @author xiongdun
 * @since 2026/12/15
 */
public interface CreditOutboxEventMapper extends BaseMapperPlus<CreditOutboxEvent, CreditOutboxEventVo> {
}

package com.folypay.mall.store.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.mall.store.domain.StoreEvidence;

/** 证据版本数据层。 */
public interface StoreEvidenceMapper extends BaseMapperPlus<StoreEvidence, StoreEvidence> {
    /** 查询订单最新版本，用于刷新恢复和乐观并发校验。 */
    default StoreEvidence findLatest(Long orderId) {
        return selectOne(QueryBuilder.lambda(StoreEvidence.class)
            .eq(true, StoreEvidence::getOrderId, orderId)
            .orderByDesc(StoreEvidence::getVersion).build().last("limit 1"));
    }
}

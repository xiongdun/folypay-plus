package com.folypay.risk.mapper;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.risk.domain.RiskExternalCostRecord;

/** 外部数据成本归因数据层。 */
public interface RiskExternalCostRecordMapper extends BaseMapperPlus<RiskExternalCostRecord, RiskExternalCostRecord> {

    default RiskExternalCostRecord selectByRequestKey(String requestKey) {
        return selectOne(Wrappers.<RiskExternalCostRecord>lambdaQuery()
            .eq(RiskExternalCostRecord::getRequestKey, requestKey)
            .orderByAsc(RiskExternalCostRecord::getCostRecordId)
            .last("limit 1"));
    }
}

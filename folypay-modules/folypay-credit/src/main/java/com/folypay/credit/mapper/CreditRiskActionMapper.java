package com.folypay.credit.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.credit.domain.CreditRiskAction;
import com.folypay.credit.domain.vo.CreditRiskActionVo;

/** credit 风险处置数据层。 */
public interface CreditRiskActionMapper extends BaseMapperPlus<CreditRiskAction, CreditRiskActionVo> {

    /** 按全局处置请求号查询幂等记录。 */
    default CreditRiskAction selectByRequestId(String requestId) {
        return selectOne(QueryBuilder.lambda(CreditRiskAction.class)
            .eq(CreditRiskAction::getActionRequestId, requestId)
            .build());
    }
}

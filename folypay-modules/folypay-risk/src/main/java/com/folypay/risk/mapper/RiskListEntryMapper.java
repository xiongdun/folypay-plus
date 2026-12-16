package com.folypay.risk.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskListEntry;
import com.folypay.risk.domain.vo.RiskListEntryVo;
import com.folypay.risk.enums.RiskListEntryStatus;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 风险名单记录数据层。
 */
public interface RiskListEntryMapper extends BaseMapperPlus<RiskListEntry, RiskListEntryVo> {

    /**
     * 查询对象在决策时点有效的名单记录，失效边界不包含在结果中。
     */
    default List<RiskListEntryVo> selectEffective(String subjectType, String subjectHash,
                                                   LocalDateTime decisionTime) {
        LambdaQueryWrapper<RiskListEntry> query = QueryBuilder.lambda(RiskListEntry.class)
            .eq(RiskListEntry::getSubjectType, subjectType)
            .eq(RiskListEntry::getSubjectHash, subjectHash)
            .eq(RiskListEntry::getEntryStatus, RiskListEntryStatus.ACTIVE.getCode())
            .le(RiskListEntry::getEffectiveTime, decisionTime)
            .orderByAsc(RiskListEntry::getListType)
            .orderByDesc(RiskListEntry::getListVersion)
            .orderByAsc(RiskListEntry::getEntryId)
            .build();
        query.and(wrapper -> wrapper.isNull(RiskListEntry::getExpireTime)
            .or().gt(RiskListEntry::getExpireTime, decisionTime));
        return selectVoList(query);
    }
}

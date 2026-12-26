package com.folypay.credit.mapper;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.CreditCollectionAssignment;

import java.util.List;

/** 催收分派记录数据层。 */
public interface CreditCollectionAssignmentMapper extends BaseMapperPlus<CreditCollectionAssignment, CreditCollectionAssignment> {
    default List<CreditCollectionAssignment> selectByCaseId(Long caseId) {
        return selectList(Wrappers.<CreditCollectionAssignment>lambdaQuery()
            .eq(CreditCollectionAssignment::getCaseId, caseId)
            .orderByAsc(CreditCollectionAssignment::getAssignedTime)
            .orderByAsc(CreditCollectionAssignment::getAssignmentId));
    }
}

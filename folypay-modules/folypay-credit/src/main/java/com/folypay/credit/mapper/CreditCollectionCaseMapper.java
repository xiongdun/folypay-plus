package com.folypay.credit.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.CreditCollectionCase;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 催收案件数据层。 */
public interface CreditCollectionCaseMapper extends BaseMapperPlus<CreditCollectionCase, CreditCollectionCase> {
    @Select("select * from credit_collection_case where loan_contract_id = #{loanContractId} "
        + "and case_status <> 'CLOSED' and del_flag = '0' order by case_id desc limit 1")
    CreditCollectionCase selectActiveByLoanContract(@Param("loanContractId") Long loanContractId);

    @Select("select count(*) from credit_collection_case where del_flag = '0' and case_status <> 'CLOSED' "
        + "and owner_id = #{ownerId}")
    long countActiveByOwner(@Param("ownerId") String ownerId);

    @Select("select count(*) from credit_collection_case where del_flag = '0' and case_status <> 'CLOSED' "
        + "and queue_code = #{queueCode}")
    long countActiveByQueue(@Param("queueCode") String queueCode);
}

package com.folypay.credit.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.CreditCollectionPromise;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;

/** 催收还款承诺数据层。 */
public interface CreditCollectionPromiseMapper extends BaseMapperPlus<CreditCollectionPromise, CreditCollectionPromise> {
    @Select("select * from credit_collection_promise where promise_no = #{promiseNo} and del_flag = '0' limit 1")
    CreditCollectionPromise selectByPromiseNo(@Param("promiseNo") String promiseNo);

    @Select("select * from credit_collection_promise where loan_contract_id = #{loanContractId} "
        + "and promise_status = 'ACTIVE' and del_flag = '0' order by promise_date asc, promise_id asc")
    List<CreditCollectionPromise> selectActiveByLoanContract(@Param("loanContractId") Long loanContractId);

    @Select("select * from credit_collection_promise where promise_status = 'ACTIVE' "
        + "and promise_date < #{today} and del_flag = '0' order by promise_date asc, promise_id asc")
    List<CreditCollectionPromise> selectDueActive(@Param("today") LocalDate today);

    @Select("select * from credit_collection_promise where case_id = #{caseId} and del_flag = '0' "
        + "order by promise_date asc, promise_id asc")
    List<CreditCollectionPromise> selectByCaseId(@Param("caseId") Long caseId);
}

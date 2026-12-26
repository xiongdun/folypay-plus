package com.folypay.credit.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.CreditCustomerFinance;
import com.folypay.credit.domain.vo.CreditCustomerFinanceVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;

/**
 * 进件收入与负债 数据层
 *
 * @author xiongdun
 * @since 2026/12/13
 */
public interface CreditCustomerFinanceMapper extends BaseMapperPlus<CreditCustomerFinance, CreditCustomerFinanceVo> {

    /** 汇总申请申报的月收入，用于月供收入比校验。 */
    @Select("select coalesce(sum(amount), 0) from credit_customer_finance "
        + "where apply_id = #{applyId} and finance_type = 'INCOME' and del_flag = '0'")
    BigDecimal sumMonthlyIncome(@Param("applyId") Long applyId);

    /** 汇总申请申报的月负债/月供。 */
    @Select("select coalesce(sum(amount), 0) from credit_customer_finance "
        + "where apply_id = #{applyId} and finance_type = 'OBLIGATION' and del_flag = '0'")
    BigDecimal sumMonthlyObligation(@Param("applyId") Long applyId);

    /** 汇总申请申报的负债余额。 */
    @Select("select coalesce(sum(balance), 0) from credit_customer_finance "
        + "where apply_id = #{applyId} and finance_type = 'OBLIGATION' and del_flag = '0'")
    BigDecimal sumObligationBalance(@Param("applyId") Long applyId);
}

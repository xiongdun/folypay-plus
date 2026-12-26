package com.folypay.credit.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.CreditCustomerBehavior;
import com.folypay.credit.domain.vo.CreditCustomerBehaviorVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 进件行为数据摘要 数据层
 *
 * @author xiongdun
 * @since 2026/12/13
 */
public interface CreditCustomerBehaviorMapper extends BaseMapperPlus<CreditCustomerBehavior, CreditCustomerBehaviorVo> {

    /**
     * 查询待解析的行为文件记录。
     */
    @Select("select * from credit_customer_behavior where del_flag = '0' "
        + "and (remark is null or (remark not like 'PARSED:%' and remark not like 'EXPIRED:%')) "
        + "order by id limit #{limit}")
    List<CreditCustomerBehavior> selectPendingParse(@Param("limit") int limit);

    /**
     * 查询到期未清理的行为文件记录。
     */
    @Select("select * from credit_customer_behavior where del_flag = '0' and create_time < #{cutoff} "
        + "and (remark is null or remark not like 'EXPIRED:%') order by id limit #{limit}")
    List<CreditCustomerBehavior> selectExpiredForCleanup(@Param("cutoff") LocalDateTime cutoff,
                                                         @Param("limit") int limit);
}

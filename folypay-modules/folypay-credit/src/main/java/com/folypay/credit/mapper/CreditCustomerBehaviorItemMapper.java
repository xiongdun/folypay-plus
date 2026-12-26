package com.folypay.credit.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.CreditCustomerBehaviorItem;
import com.folypay.credit.domain.vo.CreditCustomerBehaviorItemVo;
import org.apache.ibatis.annotations.Select;

/**
 * 进件行为数据哈希索引 数据层
 *
 * @author xiongdun
 * @since 2026/12/13
 */
public interface CreditCustomerBehaviorItemMapper extends BaseMapperPlus<CreditCustomerBehaviorItem, CreditCustomerBehaviorItemVo> {

    /**
     * 查询行为记录已有哈希索引条数，用于解析幂等判断。
     */
    @Select("select count(*) from credit_customer_behavior_item where del_flag = '0' "
        + "and behavior_id = #{behaviorId}")
    long countByBehaviorId(Long behaviorId);
}

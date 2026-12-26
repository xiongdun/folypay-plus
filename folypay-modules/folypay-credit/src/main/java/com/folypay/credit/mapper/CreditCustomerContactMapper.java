package com.folypay.credit.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.CreditCustomerContact;
import com.folypay.credit.domain.vo.CreditCustomerContactVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 进件联系人 数据层
 *
 * @author xiongdun
 * @since 2026/12/13
 */
public interface CreditCustomerContactMapper extends BaseMapperPlus<CreditCustomerContact, CreditCustomerContactVo> {

    /** 按授信申请查询联系人，用于用信风险联系人摘要。 */
    @Select("select * from credit_customer_contact where del_flag = '0' and apply_id = #{applyId} order by id")
    List<CreditCustomerContact> selectByApplyId(@Param("applyId") Long applyId);

}

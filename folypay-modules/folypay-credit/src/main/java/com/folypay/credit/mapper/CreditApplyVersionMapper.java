package com.folypay.credit.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.CreditApplyVersion;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 版本化授信申请数据层。 */
public interface CreditApplyVersionMapper extends BaseMapperPlus<CreditApplyVersion, CreditApplyVersion> {

    @Select("select * from credit_apply_version where apply_id = #{applyId} "
        + "order by version_no desc limit 1")
    CreditApplyVersion selectLatestByApplyId(@Param("applyId") Long applyId);
}

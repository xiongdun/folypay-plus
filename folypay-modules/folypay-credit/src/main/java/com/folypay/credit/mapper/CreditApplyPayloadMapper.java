package com.folypay.credit.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.CreditApplyPayload;
import com.folypay.credit.domain.vo.CreditApplyPayloadVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 进件原始报文快照 数据层
 *
 * @author xiongdun
 * @since 2026/12/13
 */
public interface CreditApplyPayloadMapper extends BaseMapperPlus<CreditApplyPayload, CreditApplyPayloadVo> {

    /** 查询授信申请最新原始报文，用于提取门店等申请上下文。 */
    @Select("select * from credit_apply_payload where del_flag = '0' and apply_id = #{applyId} "
        + "order by id desc limit 1")
    CreditApplyPayload selectLatestByApplyId(@Param("applyId") Long applyId);

}

package com.folypay.credit.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.CreditCollectionContactConsent;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 触达授权与退订数据层。 */
public interface CreditCollectionContactConsentMapper extends BaseMapperPlus<CreditCollectionContactConsent, CreditCollectionContactConsent> {
    @Select("select * from credit_collection_contact_consent where del_flag = '0' "
        + "and customer_id = #{customerId} and channel = #{channel} "
        + "and (recipient_hash = #{recipientHash} or recipient_hash = '') "
        + "order by consent_id desc limit 1")
    CreditCollectionContactConsent selectLatest(@Param("customerId") Long customerId,
                                                @Param("channel") String channel,
                                                @Param("recipientHash") String recipientHash);
}

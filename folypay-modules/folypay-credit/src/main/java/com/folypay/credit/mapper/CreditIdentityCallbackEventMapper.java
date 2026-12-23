package com.folypay.credit.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.CreditIdentityCallbackEvent;
import com.folypay.credit.domain.vo.CreditIdentityCallbackEventVo;

/** 身份供应商回跳/通知事件数据层。 */
public interface CreditIdentityCallbackEventMapper
    extends BaseMapperPlus<CreditIdentityCallbackEvent, CreditIdentityCallbackEventVo> {
}

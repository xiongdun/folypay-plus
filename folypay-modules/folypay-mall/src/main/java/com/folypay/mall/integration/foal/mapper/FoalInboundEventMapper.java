package com.folypay.mall.integration.foal.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.mall.integration.foal.domain.FoalInboundEvent;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface FoalInboundEventMapper extends BaseMapperPlus<FoalInboundEvent, FoalInboundEvent> {
}

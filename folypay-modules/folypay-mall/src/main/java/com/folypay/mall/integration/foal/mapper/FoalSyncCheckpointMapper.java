package com.folypay.mall.integration.foal.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.mall.integration.foal.domain.FoalSyncCheckpoint;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface FoalSyncCheckpointMapper extends BaseMapperPlus<FoalSyncCheckpoint, FoalSyncCheckpoint> {
}

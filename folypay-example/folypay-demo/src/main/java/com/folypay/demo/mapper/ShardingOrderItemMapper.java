package com.folypay.demo.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import com.folypay.demo.domain.ShardingOrderItem;

/**
 * ShardingOrderItemMapper 接口
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Mapper
@DS("sharding")
public interface ShardingOrderItemMapper extends BaseMapper<ShardingOrderItem> {


}

package com.folypay.mall.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.vo.MallDashboardCountRow;
import com.folypay.mall.domain.vo.MallDashboardDailyRow;
import com.folypay.mall.domain.vo.MallOrderVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单 数据层
 *
 * @author xiongdun
 * @since 2026/12/13
 */
public interface MallOrderMapper extends BaseMapperPlus<MallOrder, MallOrderVo> {

    @Select("select status as status, count(*) as total from mall_order "
        + "where del_flag = '0' group by status")
    List<MallDashboardCountRow> selectDashboardStatusCounts();

    @Select("select status as status, count(*) as total from mall_order "
        + "where del_flag = '0' and create_time >= #{beginTime} and create_time < #{endTime} "
        + "group by status")
    List<MallDashboardCountRow> selectDashboardMonthlyCounts(@Param("beginTime") LocalDateTime beginTime,
                                                             @Param("endTime") LocalDateTime endTime);

    @Select("select cast(create_time as date) as stat_date, count(*) as total from mall_order "
        + "where del_flag = '0' and create_time >= #{beginTime} and create_time < #{endTime} "
        + "group by cast(create_time as date) order by stat_date")
    List<MallDashboardDailyRow> selectDashboardDailyCounts(@Param("beginTime") LocalDateTime beginTime,
                                                           @Param("endTime") LocalDateTime endTime);

    @Select("select count(*) from mall_order where del_flag = '0' "
        + "and status in ('PENDING_CREDIT','CREDIT_APPROVED','DISBURSING')")
    long countDashboardPending();
}

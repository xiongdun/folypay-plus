package com.folypay.mall.store.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.mall.store.domain.StoreUploadTicket;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

/** 上传 ticket 数据层及数据库原子兑换。 */
public interface StoreUploadTicketMapper extends BaseMapperPlus<StoreUploadTicket, StoreUploadTicket> {

    /** 只有未使用且未过期的 ticket 能从 NEW 原子进入 REDEEMED。 */
    @Update("update store_upload_ticket set status='REDEEMED', redeemed_at=#{now}, update_time=#{now} "
        + "where ticket_hash=#{ticketHash} and status='NEW' and expire_at>#{now}")
    int consume(@Param("ticketHash") String ticketHash, @Param("now") LocalDateTime now);

    /** 重新出码立即使同订单所有旧 ticket 失效。 */
    @Update("update store_upload_ticket set status='SUPERSEDED', update_time=#{now} "
        + "where order_id=#{orderId} and status in ('NEW','REDEEMED')")
    int supersedeOrderTickets(@Param("orderId") Long orderId, @Param("now") LocalDateTime now);
}

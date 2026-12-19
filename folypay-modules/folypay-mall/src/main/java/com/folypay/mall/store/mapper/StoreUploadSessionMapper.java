package com.folypay.mall.store.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.mall.store.domain.StoreUploadSession;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

/** 公开上传会话数据层。 */
public interface StoreUploadSessionMapper extends BaseMapperPlus<StoreUploadSession, StoreUploadSession> {
    @Update("update store_upload_session set status='REVOKED', update_time=#{now} where order_id=#{orderId} and status='ACTIVE'")
    int revokeOrderSessions(@Param("orderId") Long orderId, @Param("now") LocalDateTime now);
}

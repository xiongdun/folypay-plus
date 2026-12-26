package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.risk.domain.RiskOutboxEvent;
import com.folypay.risk.domain.vo.RiskOutboxEventVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 风险 Outbox 事件数据层。
 */
public interface RiskOutboxEventMapper extends BaseMapperPlus<RiskOutboxEvent, RiskOutboxEventVo> {

    /** 查询到达投递时间的待发布/失败事件，按入队顺序返回。 */
    @Select("select * from risk_outbox_event where del_flag = '0' and publish_status in ('PENDING', 'FAIL') "
        + "and (available_time is null or available_time <= #{now}) "
        + "and (next_retry_time is null or next_retry_time <= #{now}) order by outbox_id")
    List<RiskOutboxEvent> selectDue(@Param("now") LocalDateTime now);

    /** 以乐观锁抢占待投递事件，避免重复投递。 */
    @Update("update risk_outbox_event set publish_status = 'SENDING', last_retry_time = #{now}, version = version + 1 "
        + "where outbox_id = #{outboxId} and publish_status in ('PENDING', 'FAIL') and version = #{version}")
    int claim(@Param("outboxId") Long outboxId, @Param("version") Integer version, @Param("now") LocalDateTime now);

    /** 标记事件投递成功。 */
    @Update("update risk_outbox_event set publish_status = 'SUCCESS', published_time = #{now}, "
        + "last_retry_time = #{now}, last_error = '', version = version + 1 "
        + "where outbox_id = #{outboxId} and publish_status = 'SENDING'")
    int markSuccess(@Param("outboxId") Long outboxId, @Param("now") LocalDateTime now);

    /** 记录一次失败并推进退避或死信状态。 */
    @Update("update risk_outbox_event set publish_status = #{publishStatus}, retry_count = #{retryCount}, "
        + "next_retry_time = #{nextRetryTime}, last_retry_time = #{now}, last_error = #{lastError}, "
        + "version = version + 1 where outbox_id = #{outboxId} and publish_status = 'SENDING'")
    int markFailure(@Param("outboxId") Long outboxId, @Param("retryCount") int retryCount,
                    @Param("publishStatus") String publishStatus, @Param("nextRetryTime") LocalDateTime nextRetryTime,
                    @Param("now") LocalDateTime now, @Param("lastError") String lastError);

    /** 将服务重启遗留的发送中事件恢复为可重试失败状态。 */
    @Update("update risk_outbox_event set publish_status = 'FAIL', next_retry_time = #{now}, "
        + "last_retry_time = #{now}, last_error = 'SENDING_TIMEOUT_RECOVERED', version = version + 1 "
        + "where publish_status = 'SENDING' and last_retry_time is not null and last_retry_time < #{before}")
    int recoverStuckSending(@Param("before") LocalDateTime before, @Param("now") LocalDateTime now);

    /** 人工重投复用同一事件行和事件编号，重置重试预算。 */
    @Update("update risk_outbox_event set publish_status = 'PENDING', retry_count = 0, "
        + "available_time = #{now}, next_retry_time = #{now}, last_error = '', version = version + 1 "
        + "where outbox_id = #{outboxId} and publish_status in ('PENDING', 'FAIL', 'DEAD')")
    int resetForManualReplay(@Param("outboxId") Long outboxId, @Param("now") LocalDateTime now);
}

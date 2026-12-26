package com.folypay.credit.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.CreditCollectionContactTask;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/** 自动催收触达任务数据层。 */
public interface CreditCollectionContactTaskMapper extends BaseMapperPlus<CreditCollectionContactTask, CreditCollectionContactTask> {
    @Select("select * from credit_collection_contact_task where request_no = #{requestNo} and del_flag = '0' limit 1")
    CreditCollectionContactTask selectByRequestNo(@Param("requestNo") String requestNo);

    @Select("select count(*) from credit_collection_contact_task where del_flag = '0' "
        + "and customer_id = #{customerId} and recipient_hash = #{recipientHash} "
        + "and task_status in ('SENDING','SENT','UNKNOWN') and create_time >= #{since}")
    long countAttemptsSince(@Param("customerId") Long customerId,
                            @Param("recipientHash") String recipientHash,
                            @Param("since") LocalDateTime since);

    @Select("select * from credit_collection_contact_task where del_flag = '0' "
        + "and task_status in ('PENDING','SCHEDULED','DELAYED') and scheduled_time <= #{now} "
        + "order by scheduled_time asc, task_id asc limit #{limit}")
    List<CreditCollectionContactTask> selectDue(@Param("now") LocalDateTime now,
                                                @Param("limit") int limit);

    @Select("select * from credit_collection_contact_task where del_flag = '0' "
        + "and task_status = 'UNKNOWN' order by task_id asc limit #{limit}")
    List<CreditCollectionContactTask> selectUnknown(@Param("limit") int limit);
}

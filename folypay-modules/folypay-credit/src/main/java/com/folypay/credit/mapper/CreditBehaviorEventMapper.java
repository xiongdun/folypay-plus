package com.folypay.credit.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.CreditBehaviorEvent;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 结构化申请行为事件数据层。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
public interface CreditBehaviorEventMapper extends BaseMapperPlus<CreditBehaviorEvent, CreditBehaviorEvent> {

    /**
     * 按事件编号查询有效事件，用于事件级幂等去重。
     *
     * @param eventNo 事件编号
     * @return 既有事件，不存在返回 null
     */
    @Select("select * from credit_behavior_event where del_flag = '0' and event_no = #{eventNo}")
    CreditBehaviorEvent selectByEventNo(String eventNo);

    /**
     * 查询同申请同批次已落库的事件编号。
     *
     * @param applyId 授信申请ID
     * @param batchNo 批次号
     * @return 已落库事件编号
     */
    @Select("select event_no from credit_behavior_event where del_flag = '0' and apply_id = #{applyId} "
        + "and batch_no = #{batchNo}")
    List<String> selectEventNosByApplyAndBatch(@Param("applyId") Long applyId, @Param("batchNo") String batchNo);

    /**
     * 按授信申请查询有效行为事件，按发生时间升序用于计算行为序列特征。
     *
     * @param applyId 授信申请ID
     * @return 行为事件列表
     */
    @Select("select * from credit_behavior_event where del_flag = '0' and apply_id = #{applyId} "
        + "order by event_time asc, event_id asc")
    List<CreditBehaviorEvent> selectByApplyId(@Param("applyId") Long applyId);

    /**
     * 物理清理超过保留期的事件。
     *
     * @param cutoff 保留截止时间(早于该时间的事件清理)
     * @return 清理条数
     */
    @Delete("delete from credit_behavior_event where received_time < #{cutoff}")
    int deleteBefore(@Param("cutoff") LocalDateTime cutoff);
}

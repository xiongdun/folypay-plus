package com.folypay.credit.service;

import com.folypay.credit.domain.vo.BizStatusLogVo;

import java.util.List;

/**
 * 单据状态变更记录 服务层
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface IBizStatusLogService {

    /**
     * 记录状态变迁(前后状态/操作人/原因)
     */
    void record(String bizType, Long bizId, String bizNo, String field, String fromStatus, String toStatus, String reason, String operator);

    /**
     * 在同一事务中记录完整双状态迁移及风险、事件关联。
     */
    void recordTransition(String bizType, Long bizId, String bizNo,
                          String fromProcessStatus, String toProcessStatus,
                          String fromBizStatus, String toBizStatus,
                          String action, String operator, Long riskDecisionId, String eventId);

    /**
     * 按业务单据查询状态变更记录
     */
    List<BizStatusLogVo> selectByBiz(String bizType, String bizNo);

}

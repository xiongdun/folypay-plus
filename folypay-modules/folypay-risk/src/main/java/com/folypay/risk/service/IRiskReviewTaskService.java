package com.folypay.risk.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskReviewTask;
import com.folypay.risk.domain.bo.RiskReviewTaskBo;
import com.folypay.risk.domain.vo.RiskReviewDetailVo;
import com.folypay.risk.domain.vo.RiskReviewTaskVo;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 风险复审任务生成、队列与分派服务。
 */
public interface IRiskReviewTaskService {

    /** 按原决策唯一生成或返回已有复审任务。 */
    RiskReviewTask ensureTask(RiskDecision decision);

    /** 查询任务实体。 */
    RiskReviewTask queryEntityById(Long reviewTaskId);

    /** 查询任务视图。 */
    RiskReviewTaskVo queryById(Long reviewTaskId);

    /** 分页查询人工队列。 */
    PageResult<RiskReviewTaskVo> queryQueue(RiskReviewTaskBo bo, PageQuery pageQuery);

    /** 原子领取待处理任务。 */
    RiskReviewTaskVo claim(Long reviewTaskId, Long operatorId, String operatorName);

    /** 将待处理任务分派给指定复审人员。 */
    RiskReviewTaskVo assign(Long reviewTaskId, Long assigneeId, String assigneeName,
                            Long operatorId, String operatorName);

    /** 查询机器证据并按敏感权限返回或脱敏。 */
    RiskReviewDetailVo getDetail(Long reviewTaskId, Long operatorId, boolean sensitiveAllowed);

    /** 查询已到补件期限的等待任务。 */
    List<RiskReviewTask> findExpiredSupplements(LocalDateTime now, int limit);
}

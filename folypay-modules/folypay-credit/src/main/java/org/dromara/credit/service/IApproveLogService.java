package org.dromara.credit.service;

import org.dromara.credit.domain.vo.ApproveLogVo;

import java.util.List;

/**
 * 审批记录 服务层
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface IApproveLogService {

    /**
     * 记录审批轨迹
     */
    void record(String bizType, Long bizId, String bizNo, String node, String approver, String action, String opinion);

    /**
     * 按业务单据查询审批记录
     */
    List<ApproveLogVo> selectByBiz(String bizType, String bizNo);

}

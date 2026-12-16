package com.folypay.credit.service;

import com.folypay.credit.domain.vo.ApproveLogVo;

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
     * 记录带风险决策关联的审批轨迹。
     */
    void recordRisk(String bizType, Long bizId, String bizNo, String node, String approver,
                    String action, String opinion, Long riskDecisionId);

    /**
     * 在独立事务记录阻断原因，供放款校验失败后保留审计证据。
     */
    void recordIndependent(String bizType, Long bizId, String bizNo, String node, String approver,
                           String action, String opinion, Long riskDecisionId);

    /**
     * 按业务单据查询审批记录
     */
    List<ApproveLogVo> selectByBiz(String bizType, String bizNo);

}

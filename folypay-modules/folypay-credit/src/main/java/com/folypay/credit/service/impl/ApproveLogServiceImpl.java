package com.folypay.credit.service.impl;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.credit.domain.ApproveLog;
import com.folypay.credit.domain.vo.ApproveLogVo;
import com.folypay.credit.mapper.ApproveLogMapper;
import com.folypay.credit.service.IApproveLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 审批记录 服务层实现
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@RequiredArgsConstructor
@Service
public class ApproveLogServiceImpl extends ServiceImpl<ApproveLogMapper, ApproveLog> implements IApproveLogService {

    private final ApproveLogMapper approveLogMapper;

    /**
     * record
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void record(String bizType, Long bizId, String bizNo, String node, String approver, String action, String opinion) {
        recordRisk(bizType, bizId, bizNo, node, approver, action, opinion, null);
    }

    @Override
    public void recordRisk(String bizType, Long bizId, String bizNo, String node, String approver,
                           String action, String opinion, Long riskDecisionId) {
        ApproveLog log = buildLog(bizType, bizId, bizNo, node, approver, action, opinion, riskDecisionId);
        approveLogMapper.insert(log);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordIndependent(String bizType, Long bizId, String bizNo, String node, String approver,
                                  String action, String opinion, Long riskDecisionId) {
        ApproveLog log = buildLog(bizType, bizId, bizNo, node, approver, action, opinion, riskDecisionId);
        approveLogMapper.insert(log);
    }

    private ApproveLog buildLog(String bizType, Long bizId, String bizNo, String node, String approver,
                                String action, String opinion, Long riskDecisionId) {
        ApproveLog log = new ApproveLog();
        log.setBizType(bizType);
        log.setBizId(bizId);
        log.setBizNo(bizNo);
        log.setNode(node);
        log.setApprover(approver);
        log.setAction(action);
        log.setOpinion(StringUtils.substring(opinion, 0, 500));
        log.setRiskDecisionId(riskDecisionId);
        return log;
    }

    /**
     * select by biz
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<ApproveLogVo> selectByBiz(String bizType, String bizNo) {
        return approveLogMapper.selectVoList(QueryBuilder.lambda(ApproveLog.class)
            .eq(ApproveLog::getBizType, bizType)
            .eq(ApproveLog::getBizNo, bizNo)
            .orderByAsc(ApproveLog::getLogId)
            .build());
    }

}

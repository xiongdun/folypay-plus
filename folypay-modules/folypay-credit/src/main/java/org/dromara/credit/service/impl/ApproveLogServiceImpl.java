package org.dromara.credit.service.impl;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.dromara.common.mybatis.core.query.QueryBuilder;
import org.dromara.credit.domain.ApproveLog;
import org.dromara.credit.domain.vo.ApproveLogVo;
import org.dromara.credit.mapper.ApproveLogMapper;
import org.dromara.credit.service.IApproveLogService;
import org.springframework.stereotype.Service;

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
        ApproveLog log = new ApproveLog();
        log.setBizType(bizType);
        log.setBizId(bizId);
        log.setBizNo(bizNo);
        log.setNode(node);
        log.setApprover(approver);
        log.setAction(action);
        log.setOpinion(opinion);
        approveLogMapper.insert(log);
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

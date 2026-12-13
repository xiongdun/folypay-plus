package com.folypay.credit.service.impl;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.credit.domain.BizStatusLog;
import com.folypay.credit.domain.vo.BizStatusLogVo;
import com.folypay.credit.mapper.BizStatusLogMapper;
import com.folypay.credit.service.IBizStatusLogService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 单据状态变更记录 服务层实现
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@RequiredArgsConstructor
@Service
public class BizStatusLogServiceImpl extends ServiceImpl<BizStatusLogMapper, BizStatusLog> implements IBizStatusLogService {

    private final BizStatusLogMapper bizStatusLogMapper;

    /**
     * record
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void record(String bizType, Long bizId, String bizNo, String field, String fromStatus, String toStatus, String reason, String operator) {
        BizStatusLog log = new BizStatusLog();
        log.setBizType(bizType);
        log.setBizId(bizId);
        log.setBizNo(bizNo);
        log.setField(field);
        log.setFromStatus(fromStatus);
        log.setToStatus(toStatus);
        log.setChangeReason(reason);
        log.setOperator(operator);
        bizStatusLogMapper.insert(log);
    }

    /**
     * select by biz
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<BizStatusLogVo> selectByBiz(String bizType, String bizNo) {
        return bizStatusLogMapper.selectVoList(QueryBuilder.lambda(BizStatusLog.class)
            .eq(BizStatusLog::getBizType, bizType)
            .eq(BizStatusLog::getBizNo, bizNo)
            .orderByAsc(BizStatusLog::getLogId)
            .build());
    }

}

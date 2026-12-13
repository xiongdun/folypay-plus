package com.folypay.credit.service.impl;

import lombok.RequiredArgsConstructor;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.domain.ApproveLog;
import com.folypay.credit.domain.BizStatusLog;
import com.folypay.credit.domain.CollectionRecord;
import com.folypay.credit.domain.CreditLineLog;
import com.folypay.credit.domain.FlowNodeLog;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.mapper.ApproveLogMapper;
import com.folypay.credit.mapper.BizStatusLogMapper;
import com.folypay.credit.mapper.CollectionRecordMapper;
import com.folypay.credit.mapper.CreditLineLogMapper;
import com.folypay.credit.mapper.FlowNodeLogMapper;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.service.IAuditService;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 审计回放 服务层实现
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@RequiredArgsConstructor
@Service
public class AuditServiceImpl implements IAuditService {

    private final FlowNodeLogMapper flowNodeLogMapper;
    private final ApproveLogMapper approveLogMapper;
    private final BizStatusLogMapper bizStatusLogMapper;
    private final CreditLineLogMapper creditLineLogMapper;
    private final CollectionRecordMapper collectionRecordMapper;
    private final LoanContractMapper loanContractMapper;

    /**
     * trace
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public Map<String, Object> trace(String bizType, String bizNo) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("flowNodes", flowNodeLogMapper.selectVoList(QueryBuilder.lambda(FlowNodeLog.class)
            .eq(FlowNodeLog::getBizType, bizType).eq(FlowNodeLog::getBizNo, bizNo)
            .orderByAsc(FlowNodeLog::getLogId).build()));
        result.put("approves", approveLogMapper.selectVoList(QueryBuilder.lambda(ApproveLog.class)
            .eq(ApproveLog::getBizType, bizType).eq(ApproveLog::getBizNo, bizNo)
            .orderByAsc(ApproveLog::getLogId).build()));
        result.put("statusLogs", bizStatusLogMapper.selectVoList(QueryBuilder.lambda(BizStatusLog.class)
            .eq(BizStatusLog::getBizType, bizType).eq(BizStatusLog::getBizNo, bizNo)
            .orderByAsc(BizStatusLog::getLogId).build()));
        result.put("lineLogs", creditLineLogMapper.selectVoList(QueryBuilder.lambda(CreditLineLog.class)
            .eq(CreditLineLog::getRefNo, bizNo).orderByAsc(CreditLineLog::getLogId).build()));
        result.put("collections", queryCollections(bizType, bizNo));
        return result;
    }

    /**
     * 查询催收记录(用信场景按借据号关联)
     */
    private Object queryCollections(String bizType, String bizNo) {
        if (StringUtils.notEquals("LOAN", bizType)) {
            return Collections.emptyList();
        }
        LoanContract contract = loanContractMapper.selectOne(QueryBuilder.lambda(LoanContract.class)
            .eq(LoanContract::getBillNo, bizNo).build());
        if (contract == null) {
            return Collections.emptyList();
        }
        return collectionRecordMapper.selectVoList(QueryBuilder.lambda(CollectionRecord.class)
            .eq(CollectionRecord::getLoanContractId, contract.getLoanContractId())
            .orderByAsc(CollectionRecord::getRecordId).build());
    }

}

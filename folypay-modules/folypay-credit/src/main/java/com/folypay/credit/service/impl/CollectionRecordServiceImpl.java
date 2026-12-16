package com.folypay.credit.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.credit.core.CreditRiskEventFactory;
import com.folypay.credit.domain.CollectionRecord;
import com.folypay.credit.domain.bo.CollectionRecordBo;
import com.folypay.credit.domain.vo.CollectionRecordVo;
import com.folypay.credit.mapper.CollectionRecordMapper;
import com.folypay.credit.service.ICollectionRecordService;
import com.folypay.credit.service.ICreditOutboxEventService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * 催收记录 服务层实现
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@RequiredArgsConstructor
@Service
public class CollectionRecordServiceImpl extends ServiceImpl<CollectionRecordMapper, CollectionRecord> implements ICollectionRecordService {

    private final CollectionRecordMapper collectionRecordMapper;
    private final ICreditOutboxEventService outboxEventService;

    /**
     * select page list
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public PageResult<CollectionRecordVo> selectPageList(CollectionRecordBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<CollectionRecord> lqw = buildQueryWrapper(bo);
        Page<CollectionRecordVo> page = collectionRecordMapper.selectVoPage(pageQuery.build(), lqw);
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    /**
     * insert record
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long insertRecord(CollectionRecordBo bo) {
        CollectionRecord record = MapstructUtils.convert(bo, CollectionRecord.class);
        collectionRecordMapper.insert(record);
        outboxEventService.enqueuePostloanEvent(CreditRiskEventFactory.collectionResult(record));
        return record.getRecordId();
    }

    /**
     * select by loan contract id
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<CollectionRecordVo> selectByLoanContractId(Long loanContractId) {
        return collectionRecordMapper.selectVoList(QueryBuilder.lambda(CollectionRecord.class)
            .eq(CollectionRecord::getLoanContractId, loanContractId)
            .orderByAsc(CollectionRecord::getRecordId)
            .build());
    }

    private LambdaQueryWrapper<CollectionRecord> buildQueryWrapper(CollectionRecordBo bo) {
        Map<String, Object> params = bo.getParams();
        return QueryBuilder.lambda(CollectionRecord.class)
            .eqIfPresent(CollectionRecord::getLoanContractId, bo.getLoanContractId())
            .eqIfPresent(CollectionRecord::getCustomerId, bo.getCustomerId())
            .eqIfText(CollectionRecord::getCollectionType, bo.getCollectionType())
            .eqIfText(CollectionRecord::getCollector, bo.getCollector())
            .betweenParams(CollectionRecord::getCreateTime, params, "beginTime", "endTime")
            .orderByAsc(CollectionRecord::getRecordId)
            .build();
    }

}

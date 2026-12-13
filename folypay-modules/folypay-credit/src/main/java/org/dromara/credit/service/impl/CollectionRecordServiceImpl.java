package org.dromara.credit.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.core.utils.MapstructUtils;
import org.dromara.common.mybatis.core.page.PageQuery;
import org.dromara.common.mybatis.core.query.QueryBuilder;
import org.dromara.credit.domain.CollectionRecord;
import org.dromara.credit.domain.bo.CollectionRecordBo;
import org.dromara.credit.domain.vo.CollectionRecordVo;
import org.dromara.credit.mapper.CollectionRecordMapper;
import org.dromara.credit.service.ICollectionRecordService;
import org.springframework.stereotype.Service;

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
    public void insertRecord(CollectionRecordBo bo) {
        CollectionRecord record = MapstructUtils.convert(bo, CollectionRecord.class);
        collectionRecordMapper.insert(record);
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

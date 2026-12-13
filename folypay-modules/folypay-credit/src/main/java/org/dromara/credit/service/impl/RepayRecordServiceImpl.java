package org.dromara.credit.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.mybatis.core.page.PageQuery;
import org.dromara.common.mybatis.core.query.QueryBuilder;
import org.dromara.credit.domain.RepayRecord;
import org.dromara.credit.domain.bo.RepayRecordBo;
import org.dromara.credit.domain.vo.RepayRecordVo;
import org.dromara.credit.mapper.RepayRecordMapper;
import org.dromara.credit.service.IRepayRecordService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * 还款流水 服务层实现
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@RequiredArgsConstructor
@Service
public class RepayRecordServiceImpl extends ServiceImpl<RepayRecordMapper, RepayRecord> implements IRepayRecordService {

    private final RepayRecordMapper recordMapper;

    /**
     * select page record list
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public PageResult<RepayRecordVo> selectPageRecordList(RepayRecordBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<RepayRecord> lqw = buildQueryWrapper(bo);
        Page<RepayRecordVo> page = recordMapper.selectVoPage(pageQuery.build(), lqw);
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    /**
     * select by loan contract id
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<RepayRecordVo> selectByLoanContractId(Long loanContractId) {
        return recordMapper.selectVoList(QueryBuilder.lambda(RepayRecord.class)
            .eq(RepayRecord::getLoanContractId, loanContractId)
            .orderByAsc(RepayRecord::getRecordId)
            .build());
    }

    private LambdaQueryWrapper<RepayRecord> buildQueryWrapper(RepayRecordBo bo) {
        Map<String, Object> params = bo.getParams();
        return QueryBuilder.lambda(RepayRecord.class)
            .eqIfPresent(RepayRecord::getLoanContractId, bo.getLoanContractId())
            .eqIfPresent(RepayRecord::getCustomerId, bo.getCustomerId())
            .eqIfText(RepayRecord::getPayChannel, bo.getPayChannel())
            .eqIfText(RepayRecord::getTransNo, bo.getTransNo())
            .betweenParams(RepayRecord::getRepayTime, params, "beginTime", "endTime")
            .orderByAsc(RepayRecord::getRecordId)
            .build();
    }

}

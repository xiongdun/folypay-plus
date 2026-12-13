package org.dromara.credit.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.mybatis.core.page.PageQuery;
import org.dromara.common.mybatis.core.query.QueryBuilder;
import org.dromara.credit.domain.CreditContract;
import org.dromara.credit.domain.bo.CreditContractBo;
import org.dromara.credit.domain.vo.CreditContractVo;
import org.dromara.credit.mapper.CreditContractMapper;
import org.dromara.credit.service.ICreditContractService;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * 授信合同 服务层实现
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@RequiredArgsConstructor
@Service
public class CreditContractServiceImpl extends ServiceImpl<CreditContractMapper, CreditContract> implements ICreditContractService {

    private final CreditContractMapper contractMapper;

    /**
     * select page contract list
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public PageResult<CreditContractVo> selectPageContractList(CreditContractBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<CreditContract> lqw = buildQueryWrapper(bo);
        Page<CreditContractVo> page = contractMapper.selectVoPage(pageQuery.build(), lqw);
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    /**
     * select contract by id
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public CreditContractVo selectContractById(Long contractId) {
        return contractMapper.selectVoById(contractId);
    }

    /**
     * select contract by apply id
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public CreditContractVo selectContractByApplyId(Long applyId) {
        return contractMapper.selectVoOne(QueryBuilder.lambda(CreditContract.class)
            .eq(CreditContract::getApplyId, applyId).build());
    }

    private LambdaQueryWrapper<CreditContract> buildQueryWrapper(CreditContractBo bo) {
        Map<String, Object> params = bo.getParams();
        return QueryBuilder.lambda(CreditContract.class)
            .eqIfText(CreditContract::getContractNo, bo.getContractNo())
            .eqIfPresent(CreditContract::getCustomerId, bo.getCustomerId())
            .eqIfPresent(CreditContract::getApplyId, bo.getApplyId())
            .eqIfText(CreditContract::getBizStatus, bo.getBizStatus())
            .betweenParams(CreditContract::getCreateTime, params, "beginTime", "endTime")
            .orderByAsc(CreditContract::getContractId)
            .build();
    }

}

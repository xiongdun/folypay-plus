package com.folypay.credit.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.bo.LoanContractBo;
import com.folypay.credit.domain.vo.LoanContractVo;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.service.ILoanContractService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * 用信合同(借据) 服务层实现
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@RequiredArgsConstructor
@Service
public class LoanContractServiceImpl extends ServiceImpl<LoanContractMapper, LoanContract> implements ILoanContractService {

    private final LoanContractMapper loanContractMapper;

    /**
     * select page contract list
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public PageResult<LoanContractVo> selectPageContractList(LoanContractBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<LoanContract> lqw = buildQueryWrapper(bo);
        Page<LoanContractVo> page = loanContractMapper.selectVoPage(pageQuery.build(), lqw);
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    /**
     * select contract by id
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public LoanContractVo selectContractById(Long loanContractId) {
        return loanContractMapper.selectVoById(loanContractId);
    }

    /**
     * select contract by bill no
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public LoanContractVo selectContractByBillNo(String billNo) {
        return loanContractMapper.selectVoOne(QueryBuilder.lambda(LoanContract.class)
            .eq(LoanContract::getBillNo, billNo).build());
    }

    /**
     * select by credit contract id
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<LoanContractVo> selectByCreditContractId(Long creditContractId) {
        return loanContractMapper.selectVoList(QueryBuilder.lambda(LoanContract.class)
            .eq(LoanContract::getCreditContractId, creditContractId)
            .orderByAsc(LoanContract::getLoanContractId)
            .build());
    }

    private LambdaQueryWrapper<LoanContract> buildQueryWrapper(LoanContractBo bo) {
        Map<String, Object> params = bo.getParams();
        return QueryBuilder.lambda(LoanContract.class)
            .eqIfText(LoanContract::getBillNo, bo.getBillNo())
            .eqIfPresent(LoanContract::getCustomerId, bo.getCustomerId())
            .eqIfPresent(LoanContract::getCreditContractId, bo.getCreditContractId())
            .eqIfText(LoanContract::getBizStatus, bo.getBizStatus())
            .betweenParams(LoanContract::getCreateTime, params, "beginTime", "endTime")
            .orderByAsc(LoanContract::getLoanContractId)
            .build();
    }

}

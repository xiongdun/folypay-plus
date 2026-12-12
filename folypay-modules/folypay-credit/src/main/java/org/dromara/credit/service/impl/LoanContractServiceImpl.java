package org.dromara.credit.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.mybatis.core.page.PageQuery;
import org.dromara.common.mybatis.core.query.QueryBuilder;
import org.dromara.credit.domain.LoanContract;
import org.dromara.credit.domain.bo.LoanContractBo;
import org.dromara.credit.domain.vo.LoanContractVo;
import org.dromara.credit.mapper.LoanContractMapper;
import org.dromara.credit.service.ILoanContractService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * 用信合同(借据) 服务层实现
 *
 * @author folypay
 */
@RequiredArgsConstructor
@Service
public class LoanContractServiceImpl extends ServiceImpl<LoanContractMapper, LoanContract> implements ILoanContractService {

    private final LoanContractMapper loanContractMapper;

    @Override
    public PageResult<LoanContractVo> selectPageContractList(LoanContractBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<LoanContract> lqw = buildQueryWrapper(bo);
        Page<LoanContractVo> page = loanContractMapper.selectVoPage(pageQuery.build(), lqw);
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    @Override
    public LoanContractVo selectContractById(Long loanContractId) {
        return loanContractMapper.selectVoById(loanContractId);
    }

    @Override
    public LoanContractVo selectContractByBillNo(String billNo) {
        return loanContractMapper.selectVoOne(QueryBuilder.lambda(LoanContract.class)
            .eq(LoanContract::getBillNo, billNo).build());
    }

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

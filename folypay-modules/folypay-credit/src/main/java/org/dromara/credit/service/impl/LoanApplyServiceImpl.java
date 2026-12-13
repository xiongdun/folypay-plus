package org.dromara.credit.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.core.utils.MapstructUtils;
import org.dromara.common.mybatis.core.page.PageQuery;
import org.dromara.common.mybatis.core.query.QueryBuilder;
import org.dromara.common.core.utils.StringUtils;
import org.dromara.credit.core.RepayPlanEngine;
import org.dromara.credit.core.RepayPlanResult;
import org.dromara.credit.domain.CreditProduct;
import org.dromara.credit.domain.LoanApply;
import org.dromara.credit.domain.LoanContract;
import org.dromara.credit.domain.bo.LoanApplyBo;
import org.dromara.credit.domain.vo.LoanApplyVo;
import org.dromara.credit.enums.LoanBizStatusEnum;
import org.dromara.credit.enums.LoanContractStatusEnum;
import org.dromara.credit.enums.ProcessStatusEnum;
import org.dromara.credit.mapper.CreditProductMapper;
import org.dromara.credit.mapper.LoanApplyMapper;
import org.dromara.credit.mapper.LoanContractMapper;
import org.dromara.credit.mapper.RepayScheduleMapper;
import org.dromara.credit.service.ICreditLineService;
import org.dromara.credit.service.ILoanApplyService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 用信申请 服务层实现
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@RequiredArgsConstructor
@Service
public class LoanApplyServiceImpl extends ServiceImpl<LoanApplyMapper, LoanApply> implements ILoanApplyService {

    private final LoanApplyMapper applyMapper;
    private final LoanContractMapper loanContractMapper;
    private final RepayScheduleMapper scheduleMapper;
    private final CreditProductMapper productMapper;
    private final ICreditLineService lineService;
    private final RepayPlanEngine repayPlanEngine;

    /**
     * select page apply list
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public PageResult<LoanApplyVo> selectPageApplyList(LoanApplyBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<LoanApply> lqw = buildQueryWrapper(bo);
        Page<LoanApplyVo> page = applyMapper.selectVoPage(pageQuery.build(), lqw);
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    /**
     * select apply by id
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public LoanApplyVo selectApplyById(Long loanApplyId) {
        return applyMapper.selectVoById(loanApplyId);
    }

    private LambdaQueryWrapper<LoanApply> buildQueryWrapper(LoanApplyBo bo) {
        Map<String, Object> params = bo.getParams();
        return QueryBuilder.lambda(LoanApply.class)
            .eqIfText(LoanApply::getApplyNo, bo.getApplyNo())
            .eqIfPresent(LoanApply::getCustomerId, bo.getCustomerId())
            .eqIfPresent(LoanApply::getCreditContractId, bo.getCreditContractId())
            .eqIfText(LoanApply::getProcessStatus, bo.getProcessStatus())
            .eqIfText(LoanApply::getBizStatus, bo.getBizStatus())
            .betweenParams(LoanApply::getCreateTime, params, "beginTime", "endTime")
            .orderByAsc(LoanApply::getLoanApplyId)
            .build();
    }

    /**
     * insert apply
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void insertApply(LoanApplyBo bo) {
        LoanApply apply = MapstructUtils.convert(bo, LoanApply.class);
        apply.setApplyNo("LA" + IdWorker.getId());
        apply.setProcessStatus(ProcessStatusEnum.PENDING.getCode());
        apply.setBizStatus(LoanBizStatusEnum.APPLYING.getCode());
        applyMapper.insert(apply);
    }

    /**
     * update apply
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void updateApply(LoanApplyBo bo) {
        LoanApply apply = MapstructUtils.convert(bo, LoanApply.class);
        applyMapper.updateById(apply);
    }

    /**
     * delete apply by ids
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void deleteApplyByIds(List<Long> loanApplyIds) {
        applyMapper.deleteByIds(loanApplyIds);
    }

    /**
     * approve
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void approve(LoanApplyBo bo) {
        LoanApply apply = applyMapper.selectById(bo.getLoanApplyId());
        if (apply == null) {
            throw new ServiceException("用信申请不存在");
        }
        if (StringUtils.notEquals(LoanBizStatusEnum.APPLYING.getCode(), apply.getBizStatus())) {
            throw new ServiceException("当前申请状态不允许审批,状态:" + apply.getBizStatus());
        }
        apply.setApprover(bo.getApprover());
        apply.setApproveOpinion(bo.getApproveOpinion());
        apply.setApproveTime(LocalDateTime.now());
        apply.setProcessStatus(ProcessStatusEnum.SUCCESS.getCode());
        apply.setBizStatus(LoanBizStatusEnum.TO_DISBURSE.getCode());
        applyMapper.updateById(apply);
    }

    /**
     * disburse
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void disburse(Long loanApplyId) {
        LoanApply apply = applyMapper.selectById(loanApplyId);
        if (apply == null) {
            throw new ServiceException("用信申请不存在");
        }
        if (StringUtils.notEquals(LoanBizStatusEnum.TO_DISBURSE.getCode(), apply.getBizStatus())) {
            throw new ServiceException("当前状态不允许放款,状态:" + apply.getBizStatus());
        }
        // 1. 占用额度(乐观锁 + 额度流水)
        lineService.occupy(apply.getLineId(), apply.getLoanAmount(), "用信放款", "LOAN", apply.getApplyNo());

        // 2. 生成用信合同(借据)
        CreditProduct product = productMapper.selectById(apply.getProductId());
        LoanContract contract = new LoanContract();
        contract.setBillNo("LN" + IdWorker.getId());
        contract.setCreditContractId(apply.getCreditContractId());
        contract.setLoanApplyId(apply.getLoanApplyId());
        contract.setLineId(apply.getLineId());
        contract.setCustomerId(apply.getCustomerId());
        contract.setProductId(apply.getProductId());
        contract.setPrincipal(apply.getLoanAmount());
        contract.setCurrency(apply.getCurrency());
        contract.setInterestRate(apply.getInterestRate() != null ? apply.getInterestRate()
            : (product != null ? product.getInterestRate() : null));
        contract.setCatRate(product != null ? product.getCatRate() : null);
        contract.setRepayMethod(apply.getRepayMethod());
        contract.setLoanTerm(apply.getLoanTerm());
        contract.setDisburseTime(LocalDateTime.now());
        contract.setDisburseChannel("SPEI");
        contract.setDisburseTransNo("SIM" + IdWorker.getId());
        contract.setProcessStatus("DISBURSED");
        contract.setBizStatus(LoanContractStatusEnum.REPAYING.getCode());

        // 3. 引擎生成还款计划并汇总总利息/总税/总额
        RepayPlanResult plan = repayPlanEngine.generate(contract,
            product != null ? product.getTaxRate() : null, product != null ? product.getFeeRate() : null);
        contract.setTotalInterest(plan.getTotalInterest());
        contract.setTotalTax(plan.getTotalTax());
        contract.setTotalAmount(plan.getTotalAmount());
        loanContractMapper.insert(contract);

        // 4. 回填借据ID并保存还款计划
        plan.getSchedules().forEach(s -> {
            s.setLoanContractId(contract.getLoanContractId());
            scheduleMapper.insert(s);
        });

        // 5. 更新用信申请为已放款
        apply.setBizStatus(LoanBizStatusEnum.DISBURSED.getCode());
        apply.setProcessStatus(ProcessStatusEnum.SUCCESS.getCode());
        applyMapper.updateById(apply);
    }

}

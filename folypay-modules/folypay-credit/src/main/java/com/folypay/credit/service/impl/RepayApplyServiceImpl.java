package com.folypay.credit.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.core.CreditRiskEventFactory;
import com.folypay.credit.core.WriteOffEngine;
import com.folypay.credit.core.WriteOffResult;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.RepayApply;
import com.folypay.credit.domain.RepayRecord;
import com.folypay.credit.domain.RepaySchedule;
import com.folypay.credit.domain.bo.RepayApplyBo;
import com.folypay.credit.domain.vo.RepayApplyVo;
import com.folypay.credit.enums.LoanContractStatusEnum;
import com.folypay.credit.enums.ProcessStatusEnum;
import com.folypay.credit.enums.RepayScheduleStatusEnum;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.mapper.RepayApplyMapper;
import com.folypay.credit.mapper.RepayRecordMapper;
import com.folypay.credit.mapper.RepayScheduleMapper;
import com.folypay.credit.service.ICreditLineService;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.credit.service.IRepayApplyService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * 还款申请 服务层实现
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@RequiredArgsConstructor
@Service
public class RepayApplyServiceImpl extends ServiceImpl<RepayApplyMapper, RepayApply> implements IRepayApplyService {

    private final RepayApplyMapper applyMapper;
    private final RepayScheduleMapper scheduleMapper;
    private final RepayRecordMapper recordMapper;
    private final LoanContractMapper loanContractMapper;
    private final ICreditLineService lineService;
    private final WriteOffEngine writeOffEngine;
    private final ICreditOutboxEventService outboxEventService;

    /**
     * select page apply list
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public PageResult<RepayApplyVo> selectPageApplyList(RepayApplyBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<RepayApply> lqw = buildQueryWrapper(bo);
        Page<RepayApplyVo> page = applyMapper.selectVoPage(pageQuery.build(), lqw);
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    /**
     * select apply by id
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public RepayApplyVo selectApplyById(Long repayApplyId) {
        return applyMapper.selectVoById(repayApplyId);
    }

    private LambdaQueryWrapper<RepayApply> buildQueryWrapper(RepayApplyBo bo) {
        Map<String, Object> params = bo.getParams();
        return QueryBuilder.lambda(RepayApply.class)
            .eqIfText(RepayApply::getApplyNo, bo.getApplyNo())
            .eqIfPresent(RepayApply::getLoanContractId, bo.getLoanContractId())
            .eqIfPresent(RepayApply::getCustomerId, bo.getCustomerId())
            .eqIfText(RepayApply::getProcessStatus, bo.getProcessStatus())
            .eqIfText(RepayApply::getBizStatus, bo.getBizStatus())
            .betweenParams(RepayApply::getCreateTime, params, "beginTime", "endTime")
            .orderByAsc(RepayApply::getRepayApplyId)
            .build();
    }

    /**
     * insert apply
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void insertApply(RepayApplyBo bo) {
        RepayApply apply = MapstructUtils.convert(bo, RepayApply.class);
        apply.setApplyNo("RA" + IdWorker.getId());
        apply.setRepayTime(LocalDateTime.now());
        apply.setProcessStatus(ProcessStatusEnum.PENDING.getCode());
        apply.setBizStatus("TO_VERIFY");
        applyMapper.insert(apply);
    }

    /**
     * deduct
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void deduct(Long repayApplyId) {
        RepayApply apply = applyMapper.selectById(repayApplyId);
        if (apply == null) {
            throw new ServiceException("还款申请不存在");
        }
        // 模拟支付通道扣款成功: 流程成功, 业务仍为待核销(扣款成功不等于已入账)
        apply.setProcessStatus(ProcessStatusEnum.SUCCESS.getCode());
        apply.setBizStatus("TO_VERIFY");
        applyMapper.updateById(apply);
    }

    /**
     * verify
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void verify(Long repayApplyId) {
        RepayApply apply = applyMapper.selectById(repayApplyId);
        if (apply == null) {
            throw new ServiceException("还款申请不存在");
        }
        if (StringUtils.notEquals(ProcessStatusEnum.SUCCESS.getCode(), apply.getProcessStatus())) {
            throw new ServiceException("扣款未成功,不允许核销");
        }
        if (StringUtils.notEquals("TO_VERIFY", apply.getBizStatus())) {
            throw new ServiceException("当前核销状态不允许核销,状态:" + apply.getBizStatus());
        }
        // 1. 查询借据待还计划(按期次升序)
        List<RepaySchedule> schedules = scheduleMapper.selectList(QueryBuilder.lambda(RepaySchedule.class)
            .eq(RepaySchedule::getLoanContractId, apply.getLoanContractId())
            .in(RepaySchedule::getBizStatus, Arrays.asList("NOT_DUE", "DUE", "PARTIAL", "OVERDUE"))
            .orderByAsc(RepaySchedule::getPeriod)
            .build());
        // 2. 核销(顺序冲抵 + 更新计划)
        WriteOffResult result = writeOffEngine.writeOff(schedules, apply.getRepayAmount());
        schedules.forEach(scheduleMapper::updateById);
        // 3. 生成还款流水(核销明细)
        RepayRecord record = new RepayRecord();
        record.setRepayApplyId(apply.getRepayApplyId());
        record.setLoanContractId(apply.getLoanContractId());
        record.setCreditContractId(apply.getCreditContractId());
        record.setCustomerId(apply.getCustomerId());
        record.setAmount(apply.getRepayAmount());
        record.setCurrency(apply.getCurrency());
        record.setPrincipalAmount(result.getPrincipal());
        record.setInterestAmount(result.getInterest());
        record.setFeeAmount(result.getFee());
        record.setTaxAmount(result.getTax());
        record.setOverdueAmount(result.getOverdue());
        record.setPayChannel(apply.getPayChannel());
        record.setTransNo("SIM" + IdWorker.getId());
        record.setRepayTime(LocalDateTime.now());
        record.setBizStatus("SUCCESS");
        recordMapper.insert(record);
        // 4. 循环额度恢复(按核销本金)
        LoanContract contract = loanContractMapper.selectById(apply.getLoanContractId());
        if (contract != null && result.getPrincipal().compareTo(BigDecimal.ZERO) > 0) {
            lineService.release(contract.getLineId(), result.getPrincipal(), "还款释放", "REPAY", apply.getApplyNo());
        }
        // 5. 全部期次还清则借据结清
        Long unpaidCount = scheduleMapper.selectCount(QueryBuilder.lambda(RepaySchedule.class)
            .eq(RepaySchedule::getLoanContractId, apply.getLoanContractId())
            .ne(RepaySchedule::getBizStatus, RepayScheduleStatusEnum.PAID.getCode())
            .build());
        if (unpaidCount != null && unpaidCount == 0 && contract != null) {
            contract.setBizStatus(LoanContractStatusEnum.SETTLED.getCode());
            contract.setSettleTime(LocalDateTime.now());
            loanContractMapper.updateById(contract);
        }
        // 6. 更新还款申请为已核销
        apply.setBizStatus("VERIFIED");
        apply.setVerifyTime(LocalDateTime.now());
        applyMapper.updateById(apply);
        // 7. 核销及结清事件与账务在同一本地事务写入，事务回滚时不会产生虚假行为
        outboxEventService.enqueuePostloanEvent(CreditRiskEventFactory.repaymentVerified(apply, contract, schedules, result));
        if (contract != null && LoanContractStatusEnum.SETTLED.getCode().equals(contract.getBizStatus())) {
            outboxEventService.enqueuePostloanEvent(CreditRiskEventFactory.settled(contract));
        }
    }

}

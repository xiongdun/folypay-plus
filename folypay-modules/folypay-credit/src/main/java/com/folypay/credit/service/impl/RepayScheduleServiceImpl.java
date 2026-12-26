package com.folypay.credit.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.core.CreditRiskEventFactory;
import com.folypay.credit.domain.CreditOutboxEvent;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.RepaySchedule;
import com.folypay.credit.domain.bo.RepayScheduleBo;
import com.folypay.credit.domain.vo.RepayScheduleVo;
import com.folypay.credit.enums.RepayScheduleStatusEnum;
import com.folypay.credit.liteflow.CreditFlowChainExecutor;
import com.folypay.credit.liteflow.CreditFlowContext;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.mapper.RepayScheduleMapper;
import com.folypay.credit.service.IBizStatusLogService;
import com.folypay.credit.service.CreditCollectionCaseService;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.credit.service.IRepayScheduleService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

/**
 * 还款计划 服务层实现
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class RepayScheduleServiceImpl extends ServiceImpl<RepayScheduleMapper, RepaySchedule> implements IRepayScheduleService {

    private final RepayScheduleMapper scheduleMapper;
    private final LoanContractMapper loanContractMapper;
    private final ICreditOutboxEventService outboxEventService;
    private final CreditFlowChainExecutor flowChainExecutor;
    private final IBizStatusLogService bizStatusLogService;

    @Autowired(required = false)
    private CreditCollectionCaseService collectionCaseService;

    /**
     * select page schedule list
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public PageResult<RepayScheduleVo> selectPageScheduleList(RepayScheduleBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<RepaySchedule> lqw = buildQueryWrapper(bo);
        Page<RepayScheduleVo> page = scheduleMapper.selectVoPage(pageQuery.build(), lqw);
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    /**
     * select by loan contract id
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<RepayScheduleVo> selectByLoanContractId(Long loanContractId) {
        return scheduleMapper.selectVoList(QueryBuilder.lambda(RepaySchedule.class)
            .eq(RepaySchedule::getLoanContractId, loanContractId)
            .orderByAsc(RepaySchedule::getPeriod)
            .build());
    }

    /**
     * overdue
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void overdue(Long scheduleId, BigDecimal overdueRate, BigDecimal lateFee) {
        RepaySchedule s = scheduleMapper.selectById(scheduleId);
        if (s == null) {
            throw new ServiceException("还款计划不存在");
        }
        if (StringUtils.equals(RepayScheduleStatusEnum.PAID.getCode(), s.getBizStatus())) {
            throw new ServiceException("该期已还清,无需逾期处理");
        }
        long days = ChronoUnit.DAYS.between(s.getDueDate(), LocalDateTime.now());
        if (days <= 0) {
            throw new ServiceException("未到期,无需逾期处理");
        }
        // 罚息 = 剩余本金 * 日罚息率(年利率/360) * 逾期天数 + 滞纳金
        BigDecimal remainingPrincipal = s.getPrincipal().subtract(s.getPaidPrincipal());
        BigDecimal overdueFee = remainingPrincipal.multiply(overdueRate)
            .multiply(BigDecimal.valueOf(days))
            .divide(BigDecimal.valueOf(360), 2, RoundingMode.HALF_UP);
        if (lateFee != null) {
            overdueFee = overdueFee.add(lateFee);
        }
        String fromBiz = s.getBizStatus();
        s.setOverdueFee(s.getOverdueFee().add(overdueFee));
        s.setRemainAmount(s.getRemainAmount().add(overdueFee));
        s.setBizStatus(RepayScheduleStatusEnum.OVERDUE.getCode());
        CreditFlowContext flowContext = new CreditFlowContext();
        flowContext.setBizType("POSTLOAN_OVERDUE");
        flowContext.setBizId(s.getScheduleId());
        flowContext.setBizNo(String.valueOf(s.getScheduleId()));
        flowContext.setRepaySchedule(s);
        flowContext.getVariables().put("days", days);
        flowChainExecutor.execute(CreditFlowChainExecutor.POSTLOAN_OVERDUE_CHAIN, flowContext);
        scheduleMapper.updateById(s);
        LoanContract contract = loanContractMapper.selectById(s.getLoanContractId());
        com.folypay.risk.api.domain.RemoteRiskEventBo overdueEvent =
            CreditRiskEventFactory.overdue(s, days, contract);
        CreditOutboxEvent outbox = outboxEventService.enqueuePostloanEvent(overdueEvent);
        bizStatusLogService.recordTransition("POSTLOAN_SCHEDULE", s.getScheduleId(), String.valueOf(s.getScheduleId()),
            null, null, fromBiz, s.getBizStatus(), "POSTLOAN_OVERDUE", "snail-job", null,
            outbox != null ? outbox.getEventId() : null);
        if (collectionCaseService != null) {
            try {
                collectionCaseService.handleOverdueEvent(overdueEvent);
            } catch (RuntimeException exception) {
                log.warn("credit collection case auto assignment skipped, scheduleId={}", s.getScheduleId());
            }
        }
    }

    private LambdaQueryWrapper<RepaySchedule> buildQueryWrapper(RepayScheduleBo bo) {
        Map<String, Object> params = bo.getParams();
        return QueryBuilder.lambda(RepaySchedule.class)
            .eqIfPresent(RepaySchedule::getLoanContractId, bo.getLoanContractId())
            .eqIfPresent(RepaySchedule::getCreditContractId, bo.getCreditContractId())
            .eqIfText(RepaySchedule::getBizStatus, bo.getBizStatus())
            .betweenParams(RepaySchedule::getDueDate, params, "beginDueDate", "endDueDate")
            .orderByAsc(RepaySchedule::getScheduleId)
            .build();
    }

}

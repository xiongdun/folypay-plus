package org.dromara.credit.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.mybatis.core.page.PageQuery;
import org.dromara.common.mybatis.core.query.QueryBuilder;
import org.dromara.common.core.utils.StringUtils;
import org.dromara.credit.domain.RepaySchedule;
import org.dromara.credit.domain.bo.RepayScheduleBo;
import org.dromara.credit.domain.vo.RepayScheduleVo;
import org.dromara.credit.enums.RepayScheduleStatusEnum;
import org.dromara.credit.mapper.RepayScheduleMapper;
import org.dromara.credit.service.IRepayScheduleService;
import org.springframework.stereotype.Service;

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
@RequiredArgsConstructor
@Service
public class RepayScheduleServiceImpl extends ServiceImpl<RepayScheduleMapper, RepaySchedule> implements IRepayScheduleService {

    private final RepayScheduleMapper scheduleMapper;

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
        BigDecimal overdueFee = s.getPrincipal().multiply(overdueRate)
            .multiply(BigDecimal.valueOf(days))
            .divide(BigDecimal.valueOf(360), 2, RoundingMode.HALF_UP);
        if (lateFee != null) {
            overdueFee = overdueFee.add(lateFee);
        }
        s.setOverdueFee(s.getOverdueFee().add(overdueFee));
        s.setRemainAmount(s.getRemainAmount().add(overdueFee));
        s.setBizStatus(RepayScheduleStatusEnum.OVERDUE.getCode());
        scheduleMapper.updateById(s);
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

package com.folypay.credit.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.credit.domain.bo.RepayScheduleBo;
import com.folypay.credit.domain.vo.RepayScheduleVo;

import java.math.BigDecimal;
import java.util.List;

/**
 * 还款计划 服务层
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface IRepayScheduleService {

    /**
     * 分页查询还款计划列表
     */
    PageResult<RepayScheduleVo> selectPageScheduleList(RepayScheduleBo bo, PageQuery pageQuery);

    /**
     * 根据借据ID查询还款计划列表
     */
    List<RepayScheduleVo> selectByLoanContractId(Long loanContractId);

    /**
     * 逾期判定: 计算逾期罚息并标记计划为逾期
     *
     * @param scheduleId  计划ID
     * @param overdueRate 逾期罚息年利率(小数)
     * @param lateFee     滞纳金(固定, 无则null)
     */
    void overdue(Long scheduleId, BigDecimal overdueRate, BigDecimal lateFee);

}

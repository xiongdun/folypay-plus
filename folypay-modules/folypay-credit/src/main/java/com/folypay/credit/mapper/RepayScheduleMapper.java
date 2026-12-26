package com.folypay.credit.mapper;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.mybatis.annotation.DataColumn;
import com.folypay.common.mybatis.annotation.DataPermission;
import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.CreditLoanOverdueStats;
import com.folypay.credit.domain.RepaySchedule;
import com.folypay.credit.domain.vo.RepayScheduleVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 还款计划 数据层
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface RepayScheduleMapper extends BaseMapperPlus<RepaySchedule, RepayScheduleVo> {

    /** 汇总客户当前活跃借据剩余应还本金/本息。 */
    @Select("select coalesce(sum(s.remain_amount), 0) from repay_schedule s "
        + "join loan_contract lc on s.loan_contract_id = lc.loan_contract_id "
        + "where s.del_flag = '0' and lc.del_flag = '0' and lc.customer_id = #{customerId} "
        + "and lc.biz_status in ('EFFECTIVE', 'REPAYING', 'OVERDUE') and s.biz_status <> 'PAID'")
    BigDecimal selectOutstandingByCustomerId(@Param("customerId") Long customerId);

    /** 汇总客户历史与当前逾期、最近还款时间。 */
    @Select("select "
        + "(select count(*) from repay_schedule s join loan_contract lc on s.loan_contract_id = lc.loan_contract_id "
        + "where s.del_flag = '0' and lc.del_flag = '0' and lc.customer_id = #{customerId} "
        + "and (s.biz_status = 'OVERDUE' or (s.biz_status <> 'PAID' and s.remain_amount > 0 and s.due_date < #{now}))) "
        + "as overdue_schedule_count, "
        + "(select coalesce(sum(s.remain_amount), 0) from repay_schedule s "
        + "join loan_contract lc on s.loan_contract_id = lc.loan_contract_id "
        + "where s.del_flag = '0' and lc.del_flag = '0' and lc.customer_id = #{customerId} "
        + "and (s.biz_status = 'OVERDUE' or (s.biz_status <> 'PAID' and s.remain_amount > 0 and s.due_date < #{now}))) "
        + "as overdue_amount, "
        + "(select min(s.due_date) from repay_schedule s join loan_contract lc on s.loan_contract_id = lc.loan_contract_id "
        + "where s.del_flag = '0' and lc.del_flag = '0' and lc.customer_id = #{customerId} "
        + "and (s.biz_status = 'OVERDUE' or (s.biz_status <> 'PAID' and s.remain_amount > 0 and s.due_date < #{now}))) "
        + "as earliest_overdue_due_date, "
        + "(select count(*) from loan_contract lc where lc.del_flag = '0' and lc.customer_id = #{customerId} "
        + "and lc.biz_status = 'OVERDUE') as overdue_loan_count, "
        + "(select max(s.settle_date) from repay_schedule s join loan_contract lc on s.loan_contract_id = lc.loan_contract_id "
        + "where s.del_flag = '0' and lc.del_flag = '0' and lc.customer_id = #{customerId} "
        + "and s.settle_date is not null) as last_repayment_time")
    CreditLoanOverdueStats selectOverdueStatsByCustomerId(@Param("customerId") Long customerId,
                                                          @Param("now") LocalDateTime now);

    /** 统计客户指定时间窗口内发生的逾期期数，用于反欺诈短期/近期逾期信号。 */
    @Select("select count(*) from repay_schedule s join loan_contract lc on s.loan_contract_id = lc.loan_contract_id "
        + "where s.del_flag = '0' and lc.del_flag = '0' and lc.customer_id = #{customerId} "
        + "and (s.biz_status = 'OVERDUE' or (s.biz_status <> 'PAID' and s.remain_amount > 0 and s.due_date < #{now})) "
        + "and s.due_date >= #{from}")
    long countOverdueSince(@Param("customerId") Long customerId, @Param("from") LocalDateTime from,
                           @Param("now") LocalDateTime now);

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default Page<RepayScheduleVo> selectAdminPage(Page<RepaySchedule> page, Wrapper<RepaySchedule> wrapper) {
        return this.selectVoPage(page, wrapper);
    }

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default List<RepayScheduleVo> selectAdminList(Wrapper<RepaySchedule> wrapper) {
        return this.selectVoList(wrapper);
    }
}

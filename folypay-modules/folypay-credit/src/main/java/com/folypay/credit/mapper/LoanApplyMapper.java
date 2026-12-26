package com.folypay.credit.mapper;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.mybatis.annotation.DataColumn;
import com.folypay.common.mybatis.annotation.DataPermission;
import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.admin.domain.vo.CreditDashboardCountRow;
import com.folypay.credit.admin.domain.vo.CreditDashboardDailyRow;
import com.folypay.credit.domain.LoanApply;
import com.folypay.credit.domain.vo.LoanApplyVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 用信申请 数据层
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface LoanApplyMapper extends BaseMapperPlus<LoanApply, LoanApplyVo> {

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default Page<LoanApplyVo> selectAdminPage(Page<LoanApply> page, Wrapper<LoanApply> wrapper) {
        return this.selectVoPage(page, wrapper);
    }

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default LoanApplyVo selectAdminById(Long id) {
        return this.selectVoById(id);
    }

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default List<LoanApplyVo> selectAdminList(Wrapper<LoanApply> wrapper) {
        return this.selectVoList(wrapper);
    }

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    @Select("select biz_status as status, count(*) as total from loan_apply "
        + "where del_flag = '0' group by biz_status")
    List<CreditDashboardCountRow> selectDashboardStatusCounts();

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    @Select("select biz_status as status, count(*) as total from loan_apply "
        + "where del_flag = '0' and create_time >= #{beginTime} and create_time < #{endTime} "
        + "group by biz_status")
    List<CreditDashboardCountRow> selectDashboardMonthlyCounts(@Param("beginTime") LocalDateTime beginTime,
                                                               @Param("endTime") LocalDateTime endTime);

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    @Select("select cast(create_time as date) as stat_date, count(*) as total from loan_apply "
        + "where del_flag = '0' and create_time >= #{beginTime} and create_time < #{endTime} "
        + "group by cast(create_time as date) order by stat_date")
    List<CreditDashboardDailyRow> selectDashboardDailyCounts(@Param("beginTime") LocalDateTime beginTime,
                                                             @Param("endTime") LocalDateTime endTime);

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    @Select("select count(*) from loan_apply where del_flag = '0' and biz_status = 'TO_DISBURSE'")
    long countDashboardPending();
}

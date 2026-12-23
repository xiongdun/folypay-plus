package com.folypay.credit.mapper;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.mybatis.annotation.DataColumn;
import com.folypay.common.mybatis.annotation.DataPermission;
import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.RepaySchedule;
import com.folypay.credit.domain.vo.RepayScheduleVo;

import java.util.List;

/**
 * 还款计划 数据层
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface RepayScheduleMapper extends BaseMapperPlus<RepaySchedule, RepayScheduleVo> {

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

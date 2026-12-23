package com.folypay.credit.mapper;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.mybatis.annotation.DataColumn;
import com.folypay.common.mybatis.annotation.DataPermission;
import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.RepayRecord;
import com.folypay.credit.domain.vo.RepayRecordVo;

import java.util.List;

/**
 * 还款流水 数据层
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface RepayRecordMapper extends BaseMapperPlus<RepayRecord, RepayRecordVo> {

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default Page<RepayRecordVo> selectAdminPage(Page<RepayRecord> page, Wrapper<RepayRecord> wrapper) {
        return this.selectVoPage(page, wrapper);
    }

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default List<RepayRecordVo> selectAdminList(Wrapper<RepayRecord> wrapper) {
        return this.selectVoList(wrapper);
    }
}

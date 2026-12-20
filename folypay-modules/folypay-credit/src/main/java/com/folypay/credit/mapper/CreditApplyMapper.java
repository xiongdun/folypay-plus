package com.folypay.credit.mapper;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.mybatis.annotation.DataColumn;
import com.folypay.common.mybatis.annotation.DataPermission;
import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.vo.CreditApplyVo;

import java.util.List;

/**
 * 授信申请 数据层
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface CreditApplyMapper extends BaseMapperPlus<CreditApply, CreditApplyVo> {

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default Page<CreditApplyVo> selectAdminPage(Page<CreditApply> page, Wrapper<CreditApply> wrapper) {
        return this.selectVoPage(page, wrapper);
    }

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default CreditApplyVo selectAdminById(Long id) {
        return this.selectVoById(id);
    }

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default List<CreditApplyVo> selectAdminList(Wrapper<CreditApply> wrapper) {
        return this.selectVoList(wrapper);
    }
}

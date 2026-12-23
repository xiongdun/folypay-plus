package com.folypay.credit.mapper;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.mybatis.annotation.DataColumn;
import com.folypay.common.mybatis.annotation.DataPermission;
import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.vo.CreditLineVo;

import java.util.List;

/**
 * 额度账户 数据层
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface CreditLineMapper extends BaseMapperPlus<CreditLine, CreditLineVo> {

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default Page<CreditLineVo> selectAdminPage(Page<CreditLine> page, Wrapper<CreditLine> wrapper) {
        return this.selectVoPage(page, wrapper);
    }

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default CreditLineVo selectAdminById(Long id) {
        return this.selectVoById(id);
    }

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default List<CreditLineVo> selectAdminList(Wrapper<CreditLine> wrapper) {
        return this.selectVoList(wrapper);
    }
}

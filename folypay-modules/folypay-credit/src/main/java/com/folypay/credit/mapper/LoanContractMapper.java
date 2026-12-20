package com.folypay.credit.mapper;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.folypay.common.mybatis.annotation.DataColumn;
import com.folypay.common.mybatis.annotation.DataPermission;
import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.vo.LoanContractVo;

import java.util.List;

/**
 * 用信合同 数据层
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface LoanContractMapper extends BaseMapperPlus<LoanContract, LoanContractVo> {

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default LoanContractVo selectAdminById(Long id) {
        return this.selectVoById(id);
    }

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default List<LoanContractVo> selectAdminList(Wrapper<LoanContract> wrapper) {
        return this.selectVoList(wrapper);
    }
}

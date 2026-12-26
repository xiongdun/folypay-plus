package com.folypay.credit.mapper;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.folypay.common.mybatis.annotation.DataColumn;
import com.folypay.common.mybatis.annotation.DataPermission;
import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.vo.LoanContractVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 用信合同 数据层
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface LoanContractMapper extends BaseMapperPlus<LoanContract, LoanContractVo> {

    /** 查询客户当前活跃/逾期借据，用于用信风险快照。 */
    @Select("select * from loan_contract where del_flag = '0' and customer_id = #{customerId} "
        + "and biz_status in ('EFFECTIVE', 'REPAYING', 'OVERDUE') "
        + "order by loan_contract_id desc limit 50")
    List<LoanContract> selectActiveByCustomerId(@Param("customerId") Long customerId);

    /** 统计客户历史借据数，用于判断首借标志。 */
    @Select("select count(*) from loan_contract where del_flag = '0' and customer_id = #{customerId}")
    long countByCustomerId(@Param("customerId") Long customerId);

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

package com.folypay.credit.mapper;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.mybatis.annotation.DataColumn;
import com.folypay.common.mybatis.annotation.DataPermission;
import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.CreditCustomer;
import com.folypay.credit.domain.vo.CreditCustomerVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 信贷客户 数据层
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface CreditCustomerMapper extends BaseMapperPlus<CreditCustomer, CreditCustomerVo> {

    /** 查询客户最新档案，用于用信风险快照。 */
    @Select("select * from credit_customer where del_flag = '0' and customer_id = #{customerId} "
        + "order by id desc limit 1")
    CreditCustomer selectLatestByCustomerId(@Param("customerId") Long customerId);

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default Page<CreditCustomerVo> selectAdminPage(Page<CreditCustomer> page, Wrapper<CreditCustomer> wrapper) {
        return this.selectVoPage(page, wrapper);
    }

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default CreditCustomerVo selectAdminById(Long id) {
        return this.selectVoById(id);
    }

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default List<CreditCustomerVo> selectAdminList(Wrapper<CreditCustomer> wrapper) {
        return this.selectVoList(wrapper);
    }
}

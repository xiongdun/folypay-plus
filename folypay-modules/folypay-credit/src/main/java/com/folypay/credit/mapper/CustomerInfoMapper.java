package com.folypay.credit.mapper;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.folypay.common.mybatis.annotation.DataColumn;
import com.folypay.common.mybatis.annotation.DataPermission;
import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.CustomerInfo;
import com.folypay.credit.domain.vo.CustomerInfoVo;

import java.util.List;

/**
 * 自然人客户主档 数据层
 *
 * @author xiongdun
 * @since 2026/12/13
 */
public interface CustomerInfoMapper extends BaseMapperPlus<CustomerInfo, CustomerInfoVo> {

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default CustomerInfoVo selectAdminById(Long id) {
        return this.selectVoById(id);
    }

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default List<CustomerInfoVo> selectAdminList(Wrapper<CustomerInfo> wrapper) {
        return this.selectVoList(wrapper);
    }
}

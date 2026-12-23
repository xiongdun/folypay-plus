package com.folypay.credit.mapper;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.mybatis.annotation.DataColumn;
import com.folypay.common.mybatis.annotation.DataPermission;
import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.vo.CreditProductVo;

import java.util.List;

/**
 * 信贷产品 数据层
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface CreditProductMapper extends BaseMapperPlus<CreditProduct, CreditProductVo> {

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default Page<CreditProductVo> selectAdminPage(Page<CreditProduct> page, Wrapper<CreditProduct> wrapper) {
        return this.selectVoPage(page, wrapper);
    }

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default CreditProductVo selectAdminById(Long productId) {
        return this.selectVoById(productId);
    }

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default CreditProduct selectAdminEntityById(Long productId) {
        return this.selectById(productId);
    }

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default List<CreditProductVo> selectAdminList(Wrapper<CreditProduct> wrapper) {
        return this.selectVoList(wrapper);
    }
}

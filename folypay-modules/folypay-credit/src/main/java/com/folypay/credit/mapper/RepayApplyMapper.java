package com.folypay.credit.mapper;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.mybatis.annotation.DataColumn;
import com.folypay.common.mybatis.annotation.DataPermission;
import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.credit.domain.RepayApply;
import com.folypay.credit.domain.vo.RepayApplyVo;

import java.util.List;

/**
 * 还款申请 数据层
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface RepayApplyMapper extends BaseMapperPlus<RepayApply, RepayApplyVo> {

    /**
     * 锁定读取还款申请，保证核销读取到独立提交后的最新扣款事实并串行化并发核销。
     *
     * @param repayApplyId 还款申请ID
     * @return 还款申请
     */
    default RepayApply selectByIdForUpdate(Long repayApplyId) {
        if (repayApplyId == null) {
            return null;
        }
        return selectOne(QueryBuilder.lambda(RepayApply.class)
            .eq(RepayApply::getRepayApplyId, repayApplyId)
            .last("FOR UPDATE")
            .build());
    }

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default Page<RepayApplyVo> selectAdminPage(Page<RepayApply> page, Wrapper<RepayApply> wrapper) {
        return this.selectVoPage(page, wrapper);
    }

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default RepayApplyVo selectAdminById(Long id) {
        return this.selectVoById(id);
    }

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default List<RepayApplyVo> selectAdminList(Wrapper<RepayApply> wrapper) {
        return this.selectVoList(wrapper);
    }
}

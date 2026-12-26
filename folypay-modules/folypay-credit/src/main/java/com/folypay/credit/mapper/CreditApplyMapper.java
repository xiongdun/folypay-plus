package com.folypay.credit.mapper;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.annotation.DataColumn;
import com.folypay.common.mybatis.annotation.DataPermission;
import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.vo.CreditApplyVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 授信申请 数据层
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface CreditApplyMapper extends BaseMapperPlus<CreditApply, CreditApplyVo> {

    /** 版本化申请以商城订单号和商城用户归属解析信贷内部客户ID,旧申请继续使用调用方客户ID。 */
    default Long resolveCustomerIdByMallOrder(String mallOrderNo, Long callerCustomerId) {
        if (StringUtils.isBlank(mallOrderNo) || callerCustomerId == null) {
            return callerCustomerId;
        }
        CreditApply versioned = selectOne(Wrappers.<CreditApply>lambdaQuery()
            .eq(CreditApply::getMallOrderNo, mallOrderNo)
            .eq(CreditApply::getMallUserId, callerCustomerId));
        return versioned == null || versioned.getCustomerId() == null ? callerCustomerId : versioned.getCustomerId();
    }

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

    /**
     * 按授信申请编号查询有效申请。
     *
     * @param applyNo 授信申请编号
     * @return 授信申请
     */
    @Select("select * from credit_apply where del_flag = '0' and apply_no = #{applyNo}")
    CreditApply selectByApplyNo(String applyNo);

    /**
     * 统计客户除当前申请外的历史授信申请数，用于判断是否新客。
     *
     * @param customerId 客户ID
     * @param excludeApplyId 当前申请ID
     * @return 历史申请数
     */
    @Select("select count(*) from credit_apply where del_flag = '0' and customer_id = #{customerId} "
        + "and apply_id <> #{excludeApplyId}")
    long countByCustomerExcludingApply(@Param("customerId") Long customerId,
                                       @Param("excludeApplyId") Long excludeApplyId);

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    @Select("select count(*) from credit_apply "
        + "where del_flag = '0' and process_status = 'PENDING' and biz_status = 'APPLYING'")
    long countDashboardIntakePending();

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    @Select("select count(*) from credit_apply "
        + "where del_flag = '0' and process_status = 'PROCESSING' and biz_status = 'APPLYING'")
    long countDashboardGrantPending();
}
